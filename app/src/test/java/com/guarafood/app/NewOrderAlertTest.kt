package com.guarafood.app

import com.guarafood.app.notifications.NewOrderAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NewOrderAlertTest {
    private val data = mapOf(
        "type" to "NEW_ORDER",
        "orderId" to "p1",
        "ownerId" to "leo",
        "title" to "Novo Pedido!",
        "body" to "#P1 • R$ 25,00 • Entrega",
    )

    @Test
    fun readsTheMessageSentByTheServer() =
        assertEquals(NewOrderAlert("p1", "leo", "Novo Pedido!", "#P1 • R$ 25,00 • Entrega"), NewOrderAlert.from(data))

    @Test
    fun ignoresOtherOrIncompleteMessages() {
        assertNull(NewOrderAlert.from(data + ("type" to "PROMO")))
        assertNull(NewOrderAlert.from(data - "ownerId"))
        assertNull(NewOrderAlert.from(emptyMap()))
    }
}
