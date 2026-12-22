package com.guarafood.app

import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreVideo
import com.guarafood.app.data.repository.MockStoreRepository
import com.guarafood.app.ui.screens.product.MenuItemSheetState
import com.guarafood.app.ui.screens.store.buildStoreUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StoreMenuTest {
    private val repository = MockStoreRepository()
    private val stores: List<Store> = runBlocking { repository.observeStores().first() }
    private val items: List<MenuItem> = runBlocking { repository.observeMenuItems().first() }
    private val videos: List<StoreVideo> = runBlocking { repository.observeVideos().first() }
    private val burguer = stores.first { it.id == "guara-burguer" }

    @Test
    fun tabsFollowTheStoreMenu() {
        val state = buildStoreUiState(burguer, items, videos, requestedTab = null)
        assertEquals(listOf("Mais Pedidos", "Hambúrgueres", "Combos", "Porções", "Bebidas"), state.tabs)
        assertEquals("Mais Pedidos", state.selectedTab)
        assertTrue(state.visibleItems.all { it.isMostOrdered })
    }

    @Test
    fun selectedTabFiltersItems() {
        val state = buildStoreUiState(burguer, items, videos, requestedTab = "Combos")
        assertEquals(listOf("combo-guara", "combo-casal"), state.visibleItems.map { it.id })
    }

    @Test
    fun everyVideoPointsToAnItemOfItsOwnStore() {
        val linked = stores.sumOf { buildStoreUiState(it, items, videos, null).stories.size }
        assertEquals(videos.size, linked)
    }

    @Test
    fun promotionsAreCheaperThanFullPrice() {
        assertTrue(items.all { it.currentPriceCents <= it.priceCents })
    }

    @Test
    fun sheetTurnsChoicesIntoCartLine() {
        val item = items.first { it.id == "x-guara" }
        val (cheese, bacon) = item.options
        val noOnion = item.options.first { it.id == "sem-cebola" }
        val line = MenuItemSheetState(item, burguer, note = "  bem passado ", quantity = 2)
            .withOption(cheese, 2)
            .withOption(bacon, 1)
            .withOption(bacon, 0)
            .withOption(noOnion, 5)
            .toCartLine()

        assertEquals(listOf(2, 1), line.options.map { it.quantity })
        assertEquals("bem passado", line.note)
        // (17,90 promocional + 2 x 3,00) x 2
        assertEquals(4780L, line.totalCents)
    }
}
