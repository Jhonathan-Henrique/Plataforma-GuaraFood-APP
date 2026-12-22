package com.guarafood.app.data.model

/** Os nomes são os aceitos pela função createOrder. */
enum class PaymentMethod(val label: String) {
    PIX("Pix"),
    CREDIT_CARD("Cartão de crédito"),
}

data class OrderItemOption(
    val name: String,
    val unitPriceCents: Long,
    val quantity: Int,
) {
    val totalCents: Long get() = unitPriceCents * quantity
}

/** Guarda nomes e preços do momento da compra, pois o cardápio pode mudar depois. */
data class OrderItem(
    val menuItemId: String,
    val name: String,
    val unitPriceCents: Long,
    val quantity: Int,
    val options: List<OrderItemOption> = emptyList(),
    val note: String = "",
) {
    val totalCents: Long get() = (unitPriceCents + options.sumOf { it.totalCents }) * quantity
}

data class Order(
    val id: String,
    val customerId: String,
    val customerName: String,
    val storeId: String,
    val storeName: String,
    val items: List<OrderItem>,
    val deliveryType: DeliveryType,
    /** Vazio na retirada. */
    val deliveryAddress: String,
    val deliveryFeeCents: Long,
    /** Comissão em centavos, congelada na compra: mudanças na regra não afetam pedidos antigos. */
    val commissionAmount: Long,
    val paymentMethod: PaymentMethod,
    val status: OrderStatus,
    val createdAtMillis: Long,
    val estimatedDeliveryAtMillis: Long,
) {
    /** Número curto para cliente e loja se referirem ao mesmo pedido. */
    val shortCode: String get() = id.takeLast(5).uppercase()

    val subtotalCents: Long get() = items.sumOf { it.totalCents }
    val totalCents: Long get() = subtotalCents + deliveryFeeCents

    /** Falha se [by] não puder levar o pedido a [next]; consulte antes [OrderStatus.canChangeTo]. */
    fun changeStatus(next: OrderStatus, by: OrderActor): Order {
        check(status.canChangeTo(next, by)) { "$by não pode mudar o pedido de $status para $next" }
        return copy(status = next)
    }
}

/**
 * Transforma a sacola em um pedido já pago, à espera da loja. O prazo é o tempo máximo informado por ela.
 * Usado só sem Firebase: com ele, o pedido é montado no servidor pela função createOrder.
 */
fun Cart.toOrder(id: String, customer: User, createdAtMillis: Long): Order {
    val store = checkNotNull(store) { "Sacola sem loja" }
    check(!isEmpty) { "Sacola vazia" }
    return Order(
        id = id,
        customerId = customer.id,
        customerName = customer.name,
        storeId = store.id,
        storeName = store.name,
        items = lines.map { line ->
            OrderItem(
                menuItemId = line.item.id,
                name = line.item.name,
                unitPriceCents = line.item.currentPriceCents,
                quantity = line.quantity,
                options = line.options.map { OrderItemOption(it.option.name, it.option.priceCents, it.quantity) },
                note = line.note,
            )
        },
        deliveryType = deliveryType,
        deliveryAddress = if (deliveryType == DeliveryType.ENTREGA) deliveryAddress.trim() else "",
        deliveryFeeCents = deliveryFeeCents,
        commissionAmount = commissionCents(createdAtMillis),
        paymentMethod = paymentMethod,
        status = OrderStatus.PAGO_AGUARDANDO_LOJA,
        createdAtMillis = createdAtMillis,
        estimatedDeliveryAtMillis = createdAtMillis + store.deliveryMaxMinutes * 60_000L,
    )
}
