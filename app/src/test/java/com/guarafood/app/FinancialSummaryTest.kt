package com.guarafood.app

import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.FinancialPeriod
import com.guarafood.app.data.model.FinancialSummary
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.financialSummary
import com.guarafood.app.data.model.netCents
import com.guarafood.app.data.model.pendingSummary
import com.guarafood.app.data.model.toOrder
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class FinancialSummaryTest {
    private val store =
        Store("s", "Loja", "Centro", FoodCategory.LANCHES, 0.0, 0, 20, 40, isOpen = true, deliveryFeeCents = 500)
    private val timeZone = TimeZone.getTimeZone("America/Fortaleza")

    private fun sale(
        subtotal: Long,
        status: OrderStatus = OrderStatus.CONCLUIDO,
        createdAt: Long = 1_000,
    ): Order = Cart()
        .add(store, CartLine(MenuItem("i", store.id, "Item", "", subtotal, FoodCategory.LANCHES)))
        .toOrder("$subtotal", User("u", "Ana", ""), createdAt)
        .copy(status = status)

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(timeZone).apply {
            clear()
            set(year, month - 1, day, hour, minute)
        }.timeInMillis

    @Test
    fun sumsGrossCommissionAndNet() {
        // Comissões: mínimo de R$ 1,00; 10% = R$ 2,00; sem teto, R$ 20,00.
        val summary = listOf(sale(900), sale(2_000), sale(20_000)).financialSummary(sinceMillis = 0)
        assertEquals(3, summary.orderCount)
        assertEquals(900L + 2_000 + 20_000 + 3 * 500, summary.grossCents)
        assertEquals(100L + 200 + 2_000, summary.commissionCents)
        assertEquals(24_400L - 2_300, summary.netCents)
    }

    @Test
    fun minimumAppliesToEachOrderAndNotToTheSum() {
        val summary = List(4) { sale(900) }.financialSummary(sinceMillis = 0)
        assertEquals(4 * 100L, summary.commissionCents)
    }

    @Test
    fun netOfOneOrderMatchesTheSummary() {
        val order = sale(3_800)
        assertEquals(3_800L + 500 - 380, order.netCents)
        assertEquals(order.netCents, listOf(order).financialSummary(sinceMillis = 0).netCents)
    }

    @Test
    fun onlyCompletedOrdersAreSales() {
        val orders = OrderStatus.entries.map { sale(2_000, it) }
        assertEquals(1, orders.financialSummary(sinceMillis = 0).orderCount)
        assertEquals(OrderStatus.entries.size - 2, orders.pendingSummary().orderCount)
    }

    @Test
    fun ordersBeforeThePeriodAreIgnored() {
        val orders = listOf(sale(2_000, createdAt = 99), sale(3_000, createdAt = 100))
        assertEquals(3_500L, orders.financialSummary(sinceMillis = 100).grossCents)
    }

    @Test
    fun noSalesMeansZero() {
        assertEquals(FinancialSummary(0, 0, 0), emptyList<Order>().financialSummary(sinceMillis = 0))
    }

    @Test
    fun periodsStartAtLocalMidnight() {
        val now = millis(2026, 12, 22, 23, 30)
        assertEquals(millis(2026, 12, 22, 0), FinancialPeriod.TODAY.startMillis(now, timeZone))
        assertEquals(millis(2026, 12, 1, 0), FinancialPeriod.MONTH.startMillis(now, timeZone))
    }
}
