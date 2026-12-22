package com.guarafood.app.data.model

enum class OrderActor { CLIENTE, LOJA, SISTEMA }

/**
 * Etapas do pedido e regra de estorno do GuaraFood.
 *
 * O cliente cancela sozinho só até a loja aceitar o pedido, para ela não perder comida já feita.
 * Depois disso pode apenas pedir estorno, se o pedido atrasar; quem aprova ou contesta é a loja.
 * O atraso vale também para o pedido em preparo, senão uma loja que nunca despacha prenderia o cliente.
 *
 * Estas regras escolhem os botões. Quem as faz valer é functions/src/domain/orderStatus.ts; mude os dois juntos.
 */
enum class OrderStatus(val label: String) {
    /** Só existe com um provedor de pagamento real; a loja não vê o pedido nesta etapa. */
    AGUARDANDO_PAGAMENTO("Aguardando pagamento"),
    PAGO_AGUARDANDO_LOJA("Pago, aguardando a loja"),
    EM_PREPARO("Em preparo"),
    DESPACHADO("Despachado"),
    ATRASADO("Atrasado"),
    ESTORNO_PENDENTE_LOJA("Estorno em análise pela loja"),
    CONCLUIDO("Concluído"),
    CANCELADO("Cancelado");

    val isFinal: Boolean get() = this == CONCLUIDO || this == CANCELADO

    fun canChangeTo(next: OrderStatus, by: OrderActor): Boolean = by in allowedActors(next)

    val customerCanCancel: Boolean get() = canChangeTo(CANCELADO, OrderActor.CLIENTE)

    val customerCanRequestRefund: Boolean get() = canChangeTo(ESTORNO_PENDENTE_LOJA, OrderActor.CLIENTE)

    private fun allowedActors(next: OrderStatus): Set<OrderActor> = when (this) {
        AGUARDANDO_PAGAMENTO -> when (next) {
            PAGO_AGUARDANDO_LOJA, CANCELADO -> setOf(OrderActor.SISTEMA)
            else -> emptySet()
        }
        PAGO_AGUARDANDO_LOJA -> when (next) {
            EM_PREPARO -> setOf(OrderActor.LOJA)
            CANCELADO -> setOf(OrderActor.CLIENTE, OrderActor.LOJA)
            else -> emptySet()
        }
        EM_PREPARO -> when (next) {
            DESPACHADO, CANCELADO -> setOf(OrderActor.LOJA)
            ATRASADO -> setOf(OrderActor.SISTEMA)
            else -> emptySet()
        }
        DESPACHADO -> when (next) {
            CONCLUIDO -> setOf(OrderActor.CLIENTE, OrderActor.LOJA)
            ATRASADO -> setOf(OrderActor.SISTEMA)
            else -> emptySet()
        }
        ATRASADO -> when (next) {
            CONCLUIDO -> setOf(OrderActor.CLIENTE, OrderActor.LOJA)
            ESTORNO_PENDENTE_LOJA -> setOf(OrderActor.CLIENTE)
            CANCELADO -> setOf(OrderActor.LOJA)
            else -> emptySet()
        }
        ESTORNO_PENDENTE_LOJA -> when (next) {
            CANCELADO, CONCLUIDO -> setOf(OrderActor.LOJA)
            else -> emptySet()
        }
        CONCLUIDO, CANCELADO -> emptySet()
    }

    companion object {
        /** Tolerância do servidor, depois do prazo, antes de marcar o atraso. */
        const val DELAY_GRACE_MINUTES = 15
    }
}
