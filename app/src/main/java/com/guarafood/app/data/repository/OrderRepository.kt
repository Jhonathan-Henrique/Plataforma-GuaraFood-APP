package com.guarafood.app.data.repository

import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.toOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** As gravações lançam exceção quando falham; veja [errorMessageOf]. As listas vêm do mais novo ao mais antigo. */
interface OrderRepository {
    /** Devolve o total do pedido criado, em centavos. Pode diferir da sacola se a loja acabou de mudar um preço. */
    suspend fun placeOrder(cart: Cart, customer: User): Long
    fun observeCustomerOrders(customerId: String): Flow<List<Order>>
    fun observeStoreOrders(storeId: String, sinceMillis: Long): Flow<List<Order>>

    /** Falha se o outro lado tiver mudado o pedido primeiro. */
    suspend fun changeStatus(orderId: String, next: OrderStatus, by: OrderActor)
}

/** Usado sem Firebase e nos testes: os pedidos somem quando o app fecha. */
class InMemoryOrderRepository(initialOrders: List<Order> = emptyList()) : OrderRepository {
    private val orders = MutableStateFlow(initialOrders)

    override suspend fun placeOrder(cart: Cart, customer: User): Long {
        val order = cart.toOrder("pedido-${orders.value.size + 1}", customer, System.currentTimeMillis())
        orders.update { listOf(order) + it }
        return order.totalCents
    }

    override fun observeCustomerOrders(customerId: String): Flow<List<Order>> =
        orders.map { list -> list.filter { it.customerId == customerId } }

    override fun observeStoreOrders(storeId: String, sinceMillis: Long): Flow<List<Order>> =
        orders.map { list -> list.filter { it.storeId == storeId && it.createdAtMillis >= sinceMillis } }

    override suspend fun changeStatus(orderId: String, next: OrderStatus, by: OrderActor) =
        orders.update { list -> list.map { if (it.id == orderId) it.changeStatus(next, by) else it } }
}
