package com.guarafood.app

import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.repository.MockStoreRepository
import com.guarafood.app.ui.components.formatBrl
import com.guarafood.app.ui.screens.home.buildHomeUiState
import com.guarafood.app.ui.screens.search.searchStores
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreListingTest {
    private fun store(id: String, rating: Double, reviews: Int, maxMinutes: Int) =
        Store(id, id, "Centro", FoodCategory.LANCHES, rating, reviews, 10, maxMinutes, isOpen = true)

    private val stores: List<Store> = runBlocking { MockStoreRepository().observeStores().first() }
    private val items: List<MenuItem> = runBlocking { MockStoreRepository().observeMenuItems().first() }

    @Test
    fun ranksByRatingThenReviewsThenTime() {
        val unordered = listOf(
            store("lenta", 4.8, 50, 40),
            store("rapida", 4.8, 50, 20),
            store("maisAvaliada", 4.8, 90, 60),
            store("melhorNota", 4.9, 5, 60),
        )
        assertEquals(
            listOf("melhorNota", "maisAvaliada", "rapida", "lenta"),
            buildHomeUiState(unordered, emptyList(), null).ranking.map { it.id },
        )
    }

    @Test
    fun categoryFiltersItemsAndStores() {
        val state = buildHomeUiState(stores, items, FoodCategory.PIZZA)
        assertEquals(listOf("pizzaria-central"), state.ranking.map { it.id })
        assertTrue(state.mostOrdered.all { it.item.category == FoodCategory.PIZZA })
    }

    @Test
    fun everyMockItemBelongsToAStore() {
        val ids = stores.map { it.id }.toSet()
        assertTrue(items.all { it.storeId in ids })
    }

    @Test
    fun searchIgnoresAccentsAndFindsMenuItems() {
        assertEquals(listOf("acai-do-brejo"), searchStores(stores, items, "acai").map { it.id })
        assertEquals(listOf("guara-burguer"), searchStores(stores, items, "BATATA").map { it.id })
        assertEquals(stores.size, searchStores(stores, items, "").size)
    }

    @Test
    fun formatsPriceInBrazilianReais() {
        assertEquals("R$ 19,90", formatBrl(1990))
        assertEquals("R$ 1.240,00", formatBrl(124000))
    }
}
