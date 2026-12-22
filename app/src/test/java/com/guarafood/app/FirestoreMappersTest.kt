package com.guarafood.app

import com.google.firebase.Timestamp
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.PaymentMethod
import com.guarafood.app.data.model.SelectedOption
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.UserRole
import com.guarafood.app.data.repository.menuItemFromFirestore
import com.guarafood.app.data.repository.orderFromFirestore
import com.guarafood.app.data.repository.storeFromFirestore
import com.guarafood.app.data.repository.toFirestore
import com.guarafood.app.data.repository.toOrderRequest
import com.guarafood.app.data.repository.withProfile
import java.util.Date
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FirestoreMappersTest {
    private val store = Store(
        "s", "Loja", "Centro", FoodCategory.LANCHES, 4.5, 3, 20, 40,
        isOpen = true, deliveryFeeCents = 700, ownerId = "leo", address = "Rua A, 1", phone = "83999990000",
    )
    private val cheese = MenuOption("queijo", "Queijo", 300)
    private val item = MenuItem(
        "i", "s", "X-Guará", "Pão", 1990, FoodCategory.LANCHES,
        orderCount = 7, section = "Combos", promoPriceCents = 1790, options = listOf(cheese), isAvailable = false,
        photoUrl = "https://example.com/a.jpg", videoUrl = "https://example.com/a.mp4",
    )
    private val ana = User("ana", "Ana", "ana@example.com")

    @Test
    fun storeAndItemSurviveTheRoundTrip() {
        assertEquals(store, storeFromFirestore("s", store.toFirestore()))
        assertEquals(item, menuItemFromFirestore("i", item.toFirestore()))
        val plain = item.copy(promoPriceCents = null, photoUrl = null, videoUrl = null, options = emptyList())
        assertEquals(plain, menuItemFromFirestore("i", plain.toFirestore()))
    }

    @Test
    fun storeDatesAreReadButNeverSentByTheApp() {
        val data = store.toFirestore() + mapOf("createdAt" to Timestamp(Date(5)), "promoFreeUntil" to Timestamp(Date(9)))
        val dated = storeFromFirestore("s", data)
        assertEquals(store.copy(createdAtMillis = 5, promoFreeUntilMillis = 9), dated)
        assertEquals(store.toFirestore(), dated?.toFirestore())
    }

    /** O mesmo formato gravado por functions/src/orders/createOrder.ts. */
    @Test
    fun orderWrittenByTheServerIsRead() {
        val order = orderFromFirestore(
            "p1",
            mapOf(
                "customerId" to "ana",
                "customerName" to "Ana",
                "storeId" to "s",
                "storeName" to "Loja",
                "items" to listOf(
                    mapOf(
                        "menuItemId" to "i",
                        "name" to "X-Guará",
                        "unitPrice" to 1790L,
                        "quantity" to 3L,
                        "note" to "sem sal",
                        "options" to listOf(mapOf("name" to "Queijo", "unitPrice" to 300L, "quantity" to 2L)),
                    ),
                ),
                "deliveryType" to "ENTREGA",
                "deliveryAddress" to "Rua B, 2",
                "paymentMethod" to "CREDIT_CARD",
                "subtotal" to 7170L,
                "deliveryFee" to 700L,
                "total" to 7870L,
                "commissionAmount" to 0L,
                "status" to "AGUARDANDO_PAGAMENTO",
                "payment" to mapOf("provider" to "mock", "status" to "PENDING"),
                "createdAt" to Timestamp(Date(1_000)),
                "estimatedDeliveryAt" to Timestamp(Date(2_000)),
            ),
        )
        assertEquals(7170L, order?.subtotalCents)
        assertEquals(7870L, order?.totalCents)
        assertEquals(0L, order?.commissionAmount)
        assertEquals(PaymentMethod.CREDIT_CARD, order?.paymentMethod)
        assertEquals(OrderStatus.AGUARDANDO_PAGAMENTO, order?.status)
        assertEquals("sem sal", order?.items?.single()?.note)
        assertEquals(2_000L, order?.estimatedDeliveryAtMillis)
    }

    @Test
    fun orderRequestHasNoPrices() {
        val cart = Cart(deliveryAddress = " Rua B, 2 ")
            .add(store, CartLine(item, listOf(SelectedOption(cheese, 2)), "sem sal", 3))
        val expected = mapOf(
            "requestId" to "r1",
            "storeId" to "s",
            "items" to listOf(
                mapOf(
                    "id" to "i",
                    "quantity" to 3,
                    "options" to listOf(mapOf("id" to "queijo", "quantity" to 2)),
                    "note" to "sem sal",
                ),
            ),
            "deliveryType" to "ENTREGA",
            "address" to "Rua B, 2",
            "paymentMethod" to "PIX",
        )
        assertEquals(expected, cart.toOrderRequest("r1"))
    }

    @Test
    fun incompleteDocumentsAreIgnored() {
        assertNull(storeFromFirestore("s", emptyMap()))
        assertNull(menuItemFromFirestore("i", item.toFirestore() - "price"))
        assertNull(orderFromFirestore("p", mapOf("status" to "DESCONHECIDO")))
    }

    @Test
    fun profileAddsRoleAndStoreToTheLoggedUser() {
        assertEquals(ana, ana.withProfile(ana.toFirestore()))
        val merchant = ana.withProfile(mapOf("name" to "Ana S", "role" to "MERCHANT", "storeId" to "s"))
        assertEquals(User("ana", "Ana S", "ana@example.com", UserRole.MERCHANT, "s"), merchant)
        assertEquals(UserRole.CUSTOMER, ana.withProfile(mapOf("role" to "ADMIN")).role)
    }
}
