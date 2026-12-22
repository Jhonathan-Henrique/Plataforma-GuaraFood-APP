package com.guarafood.app.ui.screens.orders

import com.guarafood.app.data.model.Order
import com.guarafood.app.data.repository.errorMessageOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.retryWhen

data class LiveOrders(
    val orders: List<Order> = emptyList(),
    val nowMillis: Long = System.currentTimeMillis(),
    val isLoading: Boolean = false,
    val hasFailed: Boolean = false,
)

/** Pedidos em tempo real, com o relógio atualizado a cada meio minuto. Se a leitura falhar, tenta de novo sozinha. */
internal fun Flow<List<Order>>.live(): Flow<LiveOrders> =
    combine(this, clock()) { orders, now -> LiveOrders(orders, now) }
        .retryWhen { cause, _ ->
            errorMessageOf { throw cause } // registra o motivo no log
            emit(LiveOrders(hasFailed = true))
            delay(RETRY_DELAY_MILLIS)
            true
        }

private fun clock(): Flow<Long> = flow {
    while (true) {
        emit(System.currentTimeMillis())
        delay(CLOCK_PERIOD_MILLIS)
    }
}

private const val CLOCK_PERIOD_MILLIS = 30_000L
private const val RETRY_DELAY_MILLIS = 10_000L
