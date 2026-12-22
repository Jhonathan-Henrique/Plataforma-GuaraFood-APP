package com.guarafood.app

import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.ui.components.formatElapsed
import com.guarafood.app.ui.components.parsePriceCents
import com.guarafood.app.ui.screens.merchant.MenuItemForm
import com.guarafood.app.ui.screens.merchant.StoreForm
import com.guarafood.app.ui.screens.merchant.isPixKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantFormsTest {
    private val validStore = StoreForm(
        name = " Rei do Pastel ", category = FoodCategory.PASTEL, address = "Rua A, 1", neighborhood = "Centro",
        phone = "(83) 99999-0000", minMinutes = "20", maxMinutes = "40", deliveryFee = "4,50", pixKey = "rei@example.com",
    )
    private val validItem = MenuItemForm(name = "Pastel", category = FoodCategory.PASTEL, price = "12,00")

    @Test
    fun readsTypedPrices() {
        val valid = mapOf(
            "19,90" to 1990L, "19.9" to 1990L, "12" to 1200L, "R$ 1.234,50" to 123450L, "1.200" to 120000L,
            "0" to 0L, "0,05" to 5L, " 7,5 " to 750L,
        )
        valid.forEach { (text, cents) -> assertEquals(text, cents, parsePriceCents(text)) }
        listOf("", "abc", "-5", "1,234", "19,90,0", "1.23.4", "99999999").forEach { assertNull(it, parsePriceCents(it)) }
    }

    @Test
    fun validStoreFormBecomesClosedStore() {
        assertTrue(validStore.validate().isEmpty)
        val store = validStore.toStore("leo")
        assertEquals("Rei do Pastel", store.name)
        assertEquals("83999990000", store.phone)
        assertEquals(450L, store.deliveryFeeCents)
        assertEquals("leo", store.ownerId)
        assertEquals(20 to 40, store.deliveryMinMinutes to store.deliveryMaxMinutes)
        assertFalse(store.isOpen)
        assertEquals(0, store.reviewCount)
    }

    @Test
    fun emptyStoreFormReportsEveryRequiredField() {
        val errors = StoreForm().validate()
        listOf(errors.name, errors.address, errors.neighborhood, errors.phone, errors.time, errors.pixKey)
            .forEach { assertNotNull(it) }
    }

    @Test
    fun rejectsImpossibleDeliveryTimes() {
        assertNotNull(validStore.copy(minMinutes = "50").validate().time)
        assertNotNull(validStore.copy(minMinutes = "0").validate().time)
        assertNotNull(validStore.copy(maxMinutes = "500").validate().time)
        assertNull(validStore.copy(minMinutes = "40").validate().time)
    }

    @Test
    fun recognizesPixKeyFormats() {
        listOf("ana@example.com", "123.456.789-00", "12.345.678/0001-90", "+55 83 99999-0000", "123e4567-e89b-12d3-a456-426614174000")
            .forEach { assertTrue(it, isPixKey(it)) }
        listOf("", "123", "minha chave", "ana@").forEach { assertFalse(it, isPixKey(it)) }
    }

    @Test
    fun promotionMustBeLowerThanPrice() {
        assertTrue(validItem.validate().isEmpty)
        assertNull(validItem.copy(promoPrice = "9,90").validate().promoPrice)
        assertNotNull(validItem.copy(promoPrice = "12,00").validate().promoPrice)
        assertNotNull(validItem.copy(promoPrice = "abc").validate().promoPrice)
        assertNotNull(validItem.copy(price = "0").validate().price)
    }

    @Test
    fun editingKeepsWhatTheFormDoesNotShow() {
        val original = validItem.toMenuItem("s", null).copy(id = "i", orderCount = 9, isAvailable = false)
        val edited = MenuItemForm(original).copy(price = "15", promoPrice = "13,50").toMenuItem("s", original)
        assertEquals(original.copy(priceCents = 1500, promoPriceCents = 1350), edited)
        assertEquals("Pastel", original.section)
    }

    @Test
    fun elapsedTimeIsShort() {
        assertEquals("Agora", formatElapsed(0, 59_000))
        assertEquals("Há 2 min", formatElapsed(0, 2 * 60_000))
        assertEquals("Há 3 h", formatElapsed(0, 3 * 60 * 60_000))
    }
}
