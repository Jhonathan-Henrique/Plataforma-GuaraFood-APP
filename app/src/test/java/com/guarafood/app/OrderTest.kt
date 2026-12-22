package com.guarafood.app

import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderActor
import com.guarafood.app.data.model.OrderActor.CLIENTE
import com.guarafood.app.data.model.OrderActor.LOJA
import com.guarafood.app.data.model.OrderActor.SISTEMA
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.OrderStatus.AGUARDANDO_PAGAMENTO
import com.guarafood.app.data.model.OrderStatus.ATRASADO
import com.guarafood.app.data.model.OrderStatus.CANCELADO
import com.guarafood.app.data.model.OrderStatus.CONCLUIDO
import com.guarafood.app.data.model.OrderStatus.DESPACHADO
import com.guarafood.app.data.model.OrderStatus.EM_PREPARO
import com.guarafood.app.data.model.OrderStatus.ESTORNO_PENDENTE_LOJA
import com.guarafood.app.data.model.OrderStatus.PAGO_AGUARDANDO_LOJA
import com.guarafood.app.data.model.SelectedOption
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.actionsFor
import com.guarafood.app.data.model.toOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderTest {
    private val store =
        Store("burguer", "Burguer", "Centro", FoodCategory.LANCHES, 4.9, 10, 20, 30, isOpen = true, deliveryFeeCents = 500)
    private val burger =
        MenuItem("x-guara", store.id, "X-Guará", "", 1990, FoodCategory.LANCHES, promoPriceCents = 1790)
    private val cart = Cart().add(
        store,
        CartLine(burger, listOf(SelectedOption(MenuOption("queijo", "Queijo extra", 300), 2)), "bem passado", 2),
    ).copy(deliveryAddress = " Rua das Flores, 10 ")

    private val ana = User("ana", "Ana Silva", "ana@example.com")

    private fun order(from: Cart = cart): Order = from.toOrder("pedido-abc12", ana, createdAtMillis = 1_000)

    @Test
    fun orderKeepsOptionsNoteAndTotalsFromCart() {
        val order = order()
        val item = order.items.single()
        assertEquals("Queijo extra", item.options.single().name)
        assertEquals("bem passado", item.note)
        assertEquals(1790L, item.unitPriceCents)
        assertEquals(cart.subtotalCents, order.subtotalCents)
        assertEquals(cart.totalCents, order.totalCents)
        assertEquals(cart.commissionCents(1_000), order.commissionAmount)
        assertEquals(store.id, order.storeId)
        assertEquals("Burguer", order.storeName)
        assertEquals("ana", order.customerId)
        assertEquals("Ana Silva", order.customerName)
        assertEquals("Rua das Flores, 10", order.deliveryAddress)
        assertEquals("ABC12", order.shortCode)
        assertEquals(DeliveryType.ENTREGA, order.deliveryType)
        assertEquals(PAGO_AGUARDANDO_LOJA, order.status)
    }

    @Test
    fun deliveryDeadlineIsTheLongestTimeOfTheStore() {
        assertEquals(1_000L + 30 * 60_000, order().estimatedDeliveryAtMillis)
    }

    @Test
    fun unpaidOrderHasNoButtons() {
        val unpaid = order().copy(status = AGUARDANDO_PAGAMENTO)
        assertTrue(unpaid.actionsFor(CLIENTE).isEmpty())
        assertTrue(unpaid.actionsFor(LOJA).isEmpty())
        assertTrue(AGUARDANDO_PAGAMENTO.canChangeTo(PAGO_AGUARDANDO_LOJA, SISTEMA))
    }

    @Test
    fun buttonsFollowTheStatusRules() {
        fun labels(status: OrderStatus, actor: OrderActor) = order().copy(status = status).actionsFor(actor).map { it.label }

        assertEquals(listOf("Cancelar"), labels(PAGO_AGUARDANDO_LOJA, CLIENTE))
        assertEquals(emptyList<String>(), labels(EM_PREPARO, CLIENTE))
        assertEquals(listOf("Confirmar entrega"), labels(DESPACHADO, CLIENTE))
        assertEquals(listOf("Pedir estorno por atraso", "Confirmar entrega"), labels(ATRASADO, CLIENTE))
        assertEquals(emptyList<String>(), labels(ESTORNO_PENDENTE_LOJA, CLIENTE))

        assertEquals(listOf("Cancelar", "Aceitar"), labels(PAGO_AGUARDANDO_LOJA, LOJA))
        assertEquals(listOf("Cancelar", "Despachar"), labels(EM_PREPARO, LOJA))
        assertEquals(listOf("Concluir"), labels(DESPACHADO, LOJA))
        assertEquals(listOf("Cancelar", "Concluir"), labels(ATRASADO, LOJA))
        assertEquals(listOf("Aprovar estorno", "Contestar"), labels(ESTORNO_PENDENTE_LOJA, LOJA))
        assertEquals(emptyList<String>(), labels(CONCLUIDO, LOJA))
    }

    @Test
    fun pickupOrderHasNoDeliveryFee() {
        val order = order(cart.copy(deliveryType = DeliveryType.RETIRADA))
        assertEquals(DeliveryType.RETIRADA, order.deliveryType)
        assertEquals(0L, order.deliveryFeeCents)
        assertEquals("", order.deliveryAddress)
    }

    @Test
    fun emptyCartCannotBecomeOrder() {
        assertThrows(IllegalStateException::class.java) { order(Cart()) }
    }

    @Test
    fun customerCancelsDirectlyOnlyUntilStoreAccepts() {
        assertEquals(listOf(PAGO_AGUARDANDO_LOJA), OrderStatus.entries.filter { it.customerCanCancel })
    }

    @Test
    fun storeCanStillCancelWhilePreparing() {
        assertTrue(EM_PREPARO.canChangeTo(CANCELADO, LOJA))
        assertFalse(EM_PREPARO.canChangeTo(CANCELADO, CLIENTE))
    }

    @Test
    fun customerRequestsRefundOnlyWhenLate() {
        assertEquals(listOf(ATRASADO), OrderStatus.entries.filter { it.customerCanRequestRefund })
    }

    @Test
    fun onlyTheSystemMarksOrderAsLate() {
        assertEquals(
            listOf(EM_PREPARO, DESPACHADO),
            OrderStatus.entries.filter { it.canChangeTo(ATRASADO, SISTEMA) },
        )
        for (from in OrderStatus.entries) {
            assertFalse(from.canChangeTo(ATRASADO, CLIENTE))
            assertFalse(from.canChangeTo(ATRASADO, LOJA))
        }
    }

    @Test
    fun orderNeverDispatchedCanStillBeRefundedOrCancelledByStore() {
        val late = order().changeStatus(EM_PREPARO, LOJA).changeStatus(ATRASADO, SISTEMA)
        assertThrows(IllegalStateException::class.java) { late.changeStatus(CANCELADO, CLIENTE) }
        assertEquals(ESTORNO_PENDENTE_LOJA, late.changeStatus(ESTORNO_PENDENTE_LOJA, CLIENTE).status)
        assertEquals(CANCELADO, late.changeStatus(CANCELADO, LOJA).status)
    }

    @Test
    fun refundIsDecidedByTheStore() {
        assertTrue(ESTORNO_PENDENTE_LOJA.canChangeTo(CANCELADO, LOJA))
        assertTrue(ESTORNO_PENDENTE_LOJA.canChangeTo(CONCLUIDO, LOJA))
        assertFalse(ESTORNO_PENDENTE_LOJA.canChangeTo(CANCELADO, CLIENTE))
    }

    @Test
    fun finalStatusesNeverChange() {
        val finals = OrderStatus.entries.filter { it.isFinal }
        assertEquals(listOf(CONCLUIDO, CANCELADO), finals)
        for (from in finals) for (to in OrderStatus.entries) for (actor in OrderActor.entries) {
            assertFalse("$from -> $to por $actor", from.canChangeTo(to, actor))
        }
    }

    @Test
    fun changeStatusFollowsTheRulesOrFails() {
        val dispatched = order().changeStatus(EM_PREPARO, LOJA).changeStatus(DESPACHADO, LOJA)
        assertThrows(IllegalStateException::class.java) { dispatched.changeStatus(CANCELADO, CLIENTE) }

        val refund = dispatched.changeStatus(ATRASADO, SISTEMA).changeStatus(ESTORNO_PENDENTE_LOJA, CLIENTE)
        assertEquals(ESTORNO_PENDENTE_LOJA, refund.status)
    }
}
