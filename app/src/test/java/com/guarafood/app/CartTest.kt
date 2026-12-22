package com.guarafood.app

import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.SelectedOption
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.repository.InMemoryCartRepository
import com.guarafood.app.ui.components.cartBarText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CartTest {
    private val store = store("burguer")
    private val burger = item("x-guara", 1990)
    private val cheese = MenuOption("queijo", "Queijo extra", 300)
    private val bacon = MenuOption("bacon", "Bacon", 400)
    private val noOnion = MenuOption("sem-cebola", "Sem cebola", 0, maxQuantity = 1)

    private fun store(id: String) =
        Store(id, id, "Centro", FoodCategory.LANCHES, 4.9, 10, 20, 30, isOpen = true, deliveryFeeCents = 500)

    private fun item(id: String, price: Long, promo: Long? = null) =
        MenuItem(id, store.id, id, "", price, FoodCategory.LANCHES, promoPriceCents = promo)

    @Test
    fun lineSumsOptionsBeforeMultiplyingByQuantity() {
        val line = CartLine(
            burger,
            listOf(SelectedOption(cheese, 2), SelectedOption(bacon, 1), SelectedOption(noOnion, 1)),
            quantity = 3,
        )
        assertEquals(1990L + 600 + 400, line.unitPriceCents)
        assertEquals(8970L, line.totalCents)
    }

    @Test
    fun refreshingUsesCurrentPricesAndDropsPausedItems() {
        val fries = item("batata", 1400)
        val sold = burger.copy(options = listOf(cheese, bacon))
        val cart = Cart(deliveryAddress = "Rua A, 1")
            .add(store, CartLine(sold, listOf(SelectedOption(cheese, 2), SelectedOption(bacon, 1)), quantity = 2))
            .add(store, CartLine(fries))
        val menu = listOf(
            sold.copy(promoPriceCents = 1790, options = listOf(cheese.copy(priceCents = 350))),
            fries.copy(isAvailable = false),
        )
        val refreshed = cart.refreshedWith(store.copy(deliveryFeeCents = 700), menu)
        assertEquals(listOf(burger.id), refreshed.lines.map { it.item.id })
        assertEquals((1790L + 2 * 350) * 2, refreshed.subtotalCents)
        assertEquals(700L, refreshed.deliveryFeeCents)
        assertEquals("Rua A, 1", refreshed.deliveryAddress)
    }

    @Test
    fun promotionalPriceReplacesFullPrice() {
        assertEquals(3580L, CartLine(item("promo", 1990, promo = 1790), quantity = 2).totalCents)
    }

    @Test
    fun totalAddsDeliveryFeeButNotCommission() {
        val cart = Cart()
            .add(store, CartLine(burger, listOf(SelectedOption(cheese, 1)), quantity = 2))
            .add(store, CartLine(item("refri", 600)))
        assertEquals(5180L, cart.subtotalCents)
        assertEquals(500L, cart.deliveryFeeCents)
        assertEquals(5680L, cart.totalCents)
        // 10% de R$ 51,80, sem contar a entrega
        assertEquals(518L, cart.commissionCents(nowMillis = 0))
        assertEquals(3, cart.itemCount)
    }

    @Test
    fun storeInTheFreePeriodPaysNoCommission() {
        val newStore = store.copy(createdAtMillis = 0)
        val cart = Cart().add(newStore, CartLine(burger))
        assertEquals(0L, cart.commissionCents(nowMillis = 1))
        assertTrue(cart.commissionCents(nowMillis = 31L * 24 * 60 * 60 * 1000) > 0)
    }

    @Test
    fun commissionHasMinimumButNoCap() {
        assertEquals(100L, Cart().add(store, CartLine(item("refri", 600))).commissionCents(nowMillis = 0))
        assertEquals(1990L, Cart().add(store, CartLine(burger, quantity = 10)).commissionCents(nowMillis = 0))
    }

    @Test
    fun pickupHasNoDeliveryFee() {
        val cart = Cart(deliveryType = DeliveryType.RETIRADA).add(store, CartLine(burger))
        assertEquals(0L, cart.deliveryFeeCents)
        assertEquals(1990L, cart.totalCents)
    }

    @Test
    fun emptyCartCostsNothing() {
        assertEquals(0L, Cart().totalCents)
        assertEquals(0L, Cart().commissionCents(nowMillis = 0))
    }

    @Test
    fun mergesOnlyIdenticalLines() {
        val cart = Cart()
            .add(store, CartLine(burger, listOf(SelectedOption(cheese, 1), SelectedOption(bacon, 1))))
            .add(store, CartLine(burger, listOf(SelectedOption(bacon, 1), SelectedOption(cheese, 1)), quantity = 2))
            .add(store, CartLine(burger, note = "bem passado"))
        assertEquals(listOf(3, 1), cart.lines.map { it.quantity })
    }

    @Test
    fun addingFromAnotherStoreStartsNewCart() {
        val other = store("pastel")
        val cart = Cart().add(store, CartLine(burger))
        assertTrue(cart.hasItemsFromAnotherStore(other.id))
        assertFalse(cart.hasItemsFromAnotherStore(store.id))

        val replaced = cart.add(other, CartLine(item("pastel-carne", 900)))
        assertEquals(other, replaced.store)
        assertEquals(900L, replaced.subtotalCents)
    }

    @Test
    fun repositoryChangesQuantityAndRemovesLines() {
        val repository = InMemoryCartRepository()
        val line = CartLine(burger)
        repository.add(store, line)
        repository.changeQuantity(line.key, 4)
        assertEquals(7960L, repository.cart.value.subtotalCents)

        repository.changeQuantity(line.key, 0)
        assertEquals(1, repository.cart.value.itemCount)

        repository.remove(line.key)
        assertEquals(Cart(), repository.cart.value)
    }

    @Test
    fun barTextUsesSingularAndPlural() {
        val cart = Cart().add(store, CartLine(burger))
        assertEquals("Ver sacola • 1 item • R$ 19,90", cartBarText(cart))
        assertEquals("Ver sacola • 2 itens • R$ 39,80", cartBarText(cart.changeQuantity(cart.lines[0].key, 2)))
    }
}
