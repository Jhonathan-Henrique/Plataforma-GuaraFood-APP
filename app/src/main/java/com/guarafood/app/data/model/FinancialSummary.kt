package com.guarafood.app.data.model

import java.util.Calendar
import java.util.TimeZone

enum class FinancialPeriod(val label: String) {
    TODAY("Hoje"),
    MONTH("Este mês");

    fun startMillis(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long =
        Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            if (this@FinancialPeriod == MONTH) set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}

data class FinancialSummary(
    val orderCount: Int = 0,
    /** Itens e taxa de entrega, já que a entrega é feita pela loja. */
    val grossCents: Long = 0,
    val commissionCents: Long = 0,
) {
    val netCents: Long get() = grossCents - commissionCents
}

/** O que o pedido rende à loja depois da comissão. */
val Order.netCents: Long get() = totalCents - commissionAmount

/** Soma os pedidos concluídos. A comissão é a gravada em cada pedido, com o mínimo já aplicado. */
fun List<Order>.financialSummary(sinceMillis: Long): FinancialSummary =
    filter { it.status == OrderStatus.CONCLUIDO && it.createdAtMillis >= sinceMillis }.summarize()

/** Pedidos pagos que ainda podem ser cancelados ou estornados, por isso fora das vendas. */
fun List<Order>.pendingSummary(): FinancialSummary = filterNot { it.status.isFinal }.summarize()

private fun List<Order>.summarize() = FinancialSummary(
    orderCount = size,
    grossCents = sumOf { it.totalCents },
    commissionCents = sumOf { it.commissionAmount },
)
