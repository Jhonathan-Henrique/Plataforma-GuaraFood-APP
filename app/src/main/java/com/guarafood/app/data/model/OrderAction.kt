package com.guarafood.app.data.model

/** Botão que leva o pedido a [next]. */
data class OrderAction(val label: String, val next: OrderStatus) {
    /** Cancelar, concluir e pedir estorno não têm volta, então a tela pergunta antes. */
    val needsConfirmation: Boolean get() = next.isFinal || next == OrderStatus.ESTORNO_PENDENTE_LOJA
}

/** Só as ações que [OrderStatus.canChangeTo] permite a [actor], com a principal por último. */
fun Order.actionsFor(actor: OrderActor): List<OrderAction> =
    listOf(OrderStatus.CANCELADO, OrderStatus.ESTORNO_PENDENTE_LOJA, OrderStatus.EM_PREPARO, OrderStatus.DESPACHADO, OrderStatus.CONCLUIDO)
        .filter { status.canChangeTo(it, actor) }
        .map { OrderAction(actionLabel(it, actor), it) }

private fun Order.actionLabel(next: OrderStatus, actor: OrderActor): String {
    val isPickup = deliveryType == DeliveryType.RETIRADA
    val isReviewingRefund = status == OrderStatus.ESTORNO_PENDENTE_LOJA
    return when (next) {
        OrderStatus.CANCELADO -> if (isReviewingRefund) "Aprovar estorno" else "Cancelar"
        OrderStatus.ESTORNO_PENDENTE_LOJA -> "Pedir estorno por atraso"
        OrderStatus.EM_PREPARO -> "Aceitar"
        OrderStatus.DESPACHADO -> if (isPickup) "Pronto para retirada" else "Despachar"
        OrderStatus.CONCLUIDO -> when {
            isReviewingRefund -> "Contestar"
            actor == OrderActor.CLIENTE -> if (isPickup) "Confirmar retirada" else "Confirmar entrega"
            else -> "Concluir"
        }
        else -> next.label
    }
}
