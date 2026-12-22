package com.guarafood.app.ui.screens.cart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.PaymentMethod
import com.guarafood.app.data.model.User
import com.guarafood.app.data.repository.CartRepository
import com.guarafood.app.data.repository.OrderRepository
import com.guarafood.app.data.repository.StoreRepository
import com.guarafood.app.data.repository.errorMessageOf
import com.guarafood.app.ui.components.formatBrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CheckoutState(
    val isLoading: Boolean = false,
    val addressError: String? = null,
    /** Sacola já conferida com a loja, à espera do "sim" do cliente. */
    val isConfirming: Boolean = false,
    val message: String? = null,
    val isOrderPlaced: Boolean = false,
)

class CartViewModel(
    private val repository: CartRepository,
    private val storeRepository: StoreRepository,
    private val orderRepository: OrderRepository,
) : ViewModel() {
    val cart: StateFlow<Cart> = repository.cart

    private val _checkout = MutableStateFlow(CheckoutState())
    val checkout: StateFlow<CheckoutState> = _checkout.asStateFlow()

    fun onQuantityChange(lineKey: String, quantity: Int) = repository.changeQuantity(lineKey, quantity)

    fun onRemoveClick(lineKey: String) = repository.remove(lineKey)

    fun onDeliveryTypeChange(type: DeliveryType) {
        repository.setDeliveryType(type)
        _checkout.update { it.copy(addressError = null) }
    }

    fun onAddressChange(address: String) {
        repository.setDeliveryAddress(address.take(MAX_ADDRESS_LENGTH))
        _checkout.update { it.copy(addressError = null) }
    }

    fun onPaymentMethodChange(method: PaymentMethod) = repository.setPaymentMethod(method)

    /** Confere preços, itens e se a loja está aberta antes de pedir a confirmação. */
    fun onCheckoutClick() {
        val cart = repository.cart.value
        val storeId = cart.store?.id
        if (storeId == null || _checkout.value.isLoading) return
        if (cart.deliveryType == DeliveryType.ENTREGA && cart.deliveryAddress.isBlank()) {
            _checkout.value = CheckoutState(addressError = "Informe a rua, o número e o bairro.")
            return
        }
        launchLoading {
            val latest = storeRepository.fetchStoreMenu(storeId)
            if (latest == null || !latest.store.isOpen) {
                _checkout.value = CheckoutState(message = "A loja está fechada no momento.")
                return@launchLoading
            }
            val refreshed = cart.refreshedWith(latest.store, latest.items)
            repository.replace(refreshed)
            _checkout.value = if (refreshed.costsTheSameAs(cart)) {
                CheckoutState(isConfirming = true)
            } else {
                CheckoutState(message = "A loja mudou preços ou itens. Confira a sacola e finalize de novo.")
            }
        }
    }

    fun onConfirmDismiss() = _checkout.update { it.copy(isConfirming = false) }

    fun onConfirmOrder(customer: User) {
        val cart = repository.cart.value
        if (cart.isEmpty || !_checkout.value.isConfirming) return
        launchLoading {
            val totalCents = orderRepository.placeOrder(cart, customer)
            repository.replace(Cart(deliveryAddress = cart.deliveryAddress, paymentMethod = cart.paymentMethod))
            val message = if (totalCents == cart.totalCents) {
                "Pedido enviado para a loja!"
            } else {
                "Pedido enviado. A loja mudou um preço agora: o total ficou em ${formatBrl(totalCents)}."
            }
            _checkout.value = CheckoutState(message = message, isOrderPlaced = true)
        }
    }

    fun onResultShown() = _checkout.update { it.copy(message = null, isOrderPlaced = false) }

    private fun launchLoading(block: suspend () -> Unit) {
        _checkout.value = CheckoutState(isLoading = true)
        viewModelScope.launch {
            errorMessageOf(block)?.let { _checkout.value = CheckoutState(message = it) }
        }
    }

    private fun Cart.costsTheSameAs(other: Cart): Boolean = totalCents == other.totalCents &&
        lines.map { it.key to it.unitPriceCents } == other.lines.map { it.key to it.unitPriceCents }

    private companion object {
        const val MAX_ADDRESS_LENGTH = 160
    }
}
