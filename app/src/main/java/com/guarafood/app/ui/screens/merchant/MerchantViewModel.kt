package com.guarafood.app.ui.screens.merchant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderAction
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.repository.MerchantRepository
import com.guarafood.app.data.repository.OrderRepository
import com.guarafood.app.data.repository.errorMessageOf
import com.guarafood.app.ui.screens.orders.LiveOrders
import com.guarafood.app.ui.screens.orders.live
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OrderQueue(val label: String, private val statuses: Set<OrderStatus>) {
    NEW("Novos", setOf(OrderStatus.PAGO_AGUARDANDO_LOJA)),
    PREPARING("Em Preparo", setOf(OrderStatus.EM_PREPARO)),
    ON_THE_WAY(
        "Despachados / Atrasados",
        setOf(OrderStatus.DESPACHADO, OrderStatus.ATRASADO, OrderStatus.ESTORNO_PENDENTE_LOJA),
    ),
    DONE("Concluídos", setOf(OrderStatus.CONCLUIDO, OrderStatus.CANCELADO));

    /** Nas filas em andamento, o prazo mais próximo vem primeiro; nas encerradas, o pedido mais recente. */
    fun of(orders: List<Order>): List<Order> {
        val queue = orders.filter { it.status in statuses }
        return if (this == DONE) queue else queue.sortedBy { it.estimatedDeliveryAtMillis }
    }
}

/** Item em edição; [original] nulo indica um item novo. */
data class ItemEditorState(
    val original: MenuItem? = null,
    val form: MenuItemForm = MenuItemForm(),
    val errors: MenuItemFormErrors = MenuItemFormErrors(),
    val isSaving: Boolean = false,
    val failure: String? = null,
)

class MerchantViewModel(
    private val storeId: String,
    private val merchantRepository: MerchantRepository,
    private val orderRepository: OrderRepository,
) : ViewModel() {

    val store: StateFlow<Store?> = merchantRepository.observeStore(storeId).asState(null)

    /** Nulo enquanto carrega. */
    val menu: StateFlow<List<MenuItem>?> = merchantRepository.observeMenu(storeId).asState(null)

    val pixKey: StateFlow<String?> = merchantRepository.observePixKey(storeId).asState(null)

    /** Os últimos 35 dias cobrem o mês inteiro do Financeiro e os pedidos ainda abertos do mês anterior. */
    val orders: StateFlow<LiveOrders> = orderRepository
        .observeStoreOrders(storeId, System.currentTimeMillis() - ORDER_HISTORY_MILLIS)
        .map { orders -> orders.filter { it.status != OrderStatus.AGUARDANDO_PAGAMENTO } }
        .live()
        .asState(LiveOrders(isLoading = true))

    private val _busyIds = MutableStateFlow<Set<String>>(emptySet())

    /** Pedidos e itens com uma gravação em andamento. */
    val busyIds: StateFlow<Set<String>> = _busyIds.asStateFlow()

    private val _editor = MutableStateFlow<ItemEditorState?>(null)
    val editor: StateFlow<ItemEditorState?> = _editor.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun onOrderAction(order: Order, action: OrderAction) = save(order.id) {
        orderRepository.changeStatus(order.id, action.next, OrderActor.LOJA)
    }

    fun onOpenChange(isOpen: Boolean) = save(storeId) { merchantRepository.setStoreOpen(storeId, isOpen) }

    fun onAvailableChange(item: MenuItem, isAvailable: Boolean) = save(item.id) {
        merchantRepository.setItemAvailable(item, isAvailable)
    }

    fun onAddItemClick() {
        _editor.value = ItemEditorState(form = MenuItemForm(category = store.value?.category ?: MenuItemForm().category))
    }

    fun onEditItemClick(item: MenuItem) {
        _editor.value = ItemEditorState(original = item, form = MenuItemForm(item))
    }

    fun onEditorChange(form: MenuItemForm) = _editor.update {
        it?.copy(form = form, errors = if (it.errors.isEmpty) it.errors else form.validate())
    }

    fun onEditorDismiss() {
        _editor.value = null
    }

    fun onEditorSave() {
        val state = _editor.value ?: return
        if (state.isSaving) return
        val errors = state.form.validate()
        _editor.value = state.copy(errors = errors, isSaving = errors.isEmpty, failure = null)
        if (!errors.isEmpty) return

        viewModelScope.launch {
            val failure = errorMessageOf {
                merchantRepository.saveMenuItem(state.form.toMenuItem(storeId, state.original))
            }
            _editor.update { if (failure == null) null else it?.copy(isSaving = false, failure = failure) }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    private fun save(id: String, block: suspend () -> Unit) {
        if (id in _busyIds.value) return
        _busyIds.update { it + id }
        viewModelScope.launch {
            errorMessageOf(block)?.let { _message.value = it }
            _busyIds.update { it - id }
        }
    }

    private fun <T> Flow<T>.asState(initial: T): StateFlow<T> = retryWhen { cause, _ ->
        _message.value = errorMessageOf { throw cause }
        delay(RETRY_DELAY_MILLIS)
        true
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    private companion object {
        const val ORDER_HISTORY_MILLIS = 35L * 24 * 60 * 60 * 1000
        const val RETRY_DELAY_MILLIS = 10_000L
    }
}
