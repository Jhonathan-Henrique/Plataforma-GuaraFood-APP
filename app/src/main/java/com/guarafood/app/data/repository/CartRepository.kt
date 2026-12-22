package com.guarafood.app.data.repository

import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.PaymentMethod
import com.guarafood.app.data.model.Store
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface CartRepository {
    val cart: StateFlow<Cart>
    fun add(store: Store, line: CartLine)
    fun changeQuantity(lineKey: String, quantity: Int)
    fun remove(lineKey: String)
    fun setDeliveryType(type: DeliveryType)
    fun setDeliveryAddress(address: String)
    fun setPaymentMethod(method: PaymentMethod)
    fun replace(cart: Cart)
}

/** A sacola vive na memória e se perde quando o app é encerrado. */
class InMemoryCartRepository : CartRepository {
    private val _cart = MutableStateFlow(Cart())
    override val cart: StateFlow<Cart> = _cart.asStateFlow()

    override fun add(store: Store, line: CartLine) = _cart.update { it.add(store, line) }

    override fun changeQuantity(lineKey: String, quantity: Int) = _cart.update { it.changeQuantity(lineKey, quantity) }

    override fun remove(lineKey: String) = _cart.update { it.remove(lineKey) }

    override fun setDeliveryType(type: DeliveryType) = _cart.update { it.copy(deliveryType = type) }

    override fun setDeliveryAddress(address: String) = _cart.update { it.copy(deliveryAddress = address) }

    override fun setPaymentMethod(method: PaymentMethod) = _cart.update { it.copy(paymentMethod = method) }

    override fun replace(cart: Cart) {
        _cart.value = cart
    }
}
