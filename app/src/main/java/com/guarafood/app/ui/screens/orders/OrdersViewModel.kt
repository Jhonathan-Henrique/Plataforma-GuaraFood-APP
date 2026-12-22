package com.guarafood.app.ui.screens.orders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderAction
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.repository.AuthRepository
import com.guarafood.app.data.repository.OrderRepository
import com.guarafood.app.data.repository.errorMessageOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OrdersViewModel(auth: AuthRepository, private val repository: OrderRepository) : ViewModel() {

    /** Nulo para visitantes. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<LiveOrders?> = auth.currentUserFlow
        .map { it?.id }
        .distinctUntilChanged()
        .flatMapLatest { userId ->
            if (userId == null) {
                flowOf(null)
            } else {
                repository.observeCustomerOrders(userId).live()
                    .onStart { emit(LiveOrders(isLoading = true)) }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LiveOrders(isLoading = true))

    private val _busyOrderIds = MutableStateFlow<Set<String>>(emptySet())
    val busyOrderIds: StateFlow<Set<String>> = _busyOrderIds.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun onAction(order: Order, action: OrderAction) {
        if (order.id in _busyOrderIds.value) return
        _busyOrderIds.update { it + order.id }
        viewModelScope.launch {
            _message.value = errorMessageOf { repository.changeStatus(order.id, action.next, OrderActor.CLIENTE) }
            _busyOrderIds.update { it - order.id }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }
}
