package com.guarafood.app.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.User
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Lê os pedidos direto do Firestore, em tempo real, e muda tudo pelas Cloud Functions (pasta functions/), que calculam
 * os valores e conferem cada etapa. As consultas dependem dos índices de firestore.indexes.json.
 */
class FirestoreOrderRepository(
    db: FirebaseFirestore,
    private val functions: FirebaseFunctions,
) : OrderRepository {

    private val orders = db.collection(Collections.ORDERS)

    private data class Attempt(val cart: Cart, val customerId: String, val requestId: String)

    /** Tentativa sem resposta. Repeti-la com o mesmo id devolve o pedido já criado, em vez de criar e cobrar outro. */
    private var unansweredAttempt: Attempt? = null

    /** O servidor identifica o cliente pelo login; [customer] só separa as tentativas de contas diferentes. */
    override suspend fun placeOrder(cart: Cart, customer: User): Long {
        val attempt = unansweredAttempt?.takeIf { it.cart == cart && it.customerId == customer.id }
            ?: Attempt(cart, customer.id, UUID.randomUUID().toString())
        unansweredAttempt = attempt
        val result = try {
            call("createOrder", cart.toOrderRequest(attempt.requestId))
        } catch (e: FirebaseFunctionsException) {
            if (e.code !in UnansweredCodes) unansweredAttempt = null
            throw e
        }
        unansweredAttempt = null
        return (result["total"] as Number).toLong()
    }

    override fun observeCustomerOrders(customerId: String): Flow<List<Order>> = orders
        .whereEqualTo("customerId", customerId)
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(CUSTOMER_ORDERS_LIMIT)
        .observe()

    override fun observeStoreOrders(storeId: String, sinceMillis: Long): Flow<List<Order>> = orders
        .whereEqualTo("storeId", storeId)
        .whereGreaterThanOrEqualTo("createdAt", Timestamp(Date(sinceMillis)))
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .observe()

    override suspend fun changeStatus(orderId: String, next: OrderStatus, by: OrderActor) {
        val isRefundRequest = by == OrderActor.CLIENTE &&
            (next == OrderStatus.CANCELADO || next == OrderStatus.ESTORNO_PENDENTE_LOJA)
        if (isRefundRequest) {
            call("requestOrderRefund", mapOf("orderId" to orderId))
        } else {
            call("changeOrderStatus", mapOf("orderId" to orderId, "status" to next.name))
        }
    }

    private suspend fun call(name: String, data: FirestoreData): Map<*, *> =
        functions.getHttpsCallable(name).call(data).await().data as Map<*, *>

    private fun Query.observe(): Flow<List<Order>> =
        snapshots().map { snapshot -> snapshot.documents.mapNotNull { orderFromFirestore(it.id, it.data.orEmpty()) } }

    private companion object {
        const val CUSTOMER_ORDERS_LIMIT = 50L

        /** Falhas em que não dá para saber se o servidor chegou a criar o pedido. */
        val UnansweredCodes = setOf(Code.INTERNAL, Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED, Code.UNKNOWN, Code.CANCELLED)
    }
}
