package com.guarafood.app.ui.screens.store

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreVideo
import com.guarafood.app.data.repository.StoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Vídeo já ligado ao item do cardápio que ele divulga. */
data class MenuStory(val video: StoreVideo, val item: MenuItem)

data class StoreUiState(
    val isLoading: Boolean = true,
    val store: Store? = null,
    val stories: List<MenuStory> = emptyList(),
    val tabs: List<String> = emptyList(),
    val selectedTab: String? = null,
    val visibleItems: List<MenuItem> = emptyList(),
)

class StoreViewModel(storeId: String, repository: StoreRepository) : ViewModel() {

    private val selectedTab = MutableStateFlow<String?>(null)

    val uiState: StateFlow<StoreUiState> = combine(
        repository.observeStores(),
        repository.observeMenuItems(),
        repository.observeVideos(),
        selectedTab,
    ) { stores, items, videos, tab ->
        buildStoreUiState(stores.find { it.id == storeId }, items, videos, tab)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StoreUiState())

    fun onTabClick(tab: String) {
        selectedTab.value = tab
    }
}

internal const val MOST_ORDERED_TAB = "Mais Pedidos"

/** As abas vêm do cardápio da loja; "Mais Pedidos" só aparece quando há itens com esse selo. */
internal fun buildStoreUiState(
    store: Store?,
    allItems: List<MenuItem>,
    allVideos: List<StoreVideo>,
    requestedTab: String?,
): StoreUiState {
    if (store == null) return StoreUiState(isLoading = false)

    val menu = allItems.filter { it.storeId == store.id }
    val itemsById = menu.associateBy { it.id }
    val sections = menu.map { it.section }.distinct()
    val tabs = if (menu.any { it.isMostOrdered }) listOf(MOST_ORDERED_TAB) + sections else sections
    val tab = requestedTab?.takeIf { it in tabs } ?: tabs.firstOrNull()

    return StoreUiState(
        isLoading = false,
        store = store,
        stories = allVideos
            .filter { it.storeId == store.id }
            .mapNotNull { video -> itemsById[video.menuItemId]?.let { MenuStory(video, it) } },
        tabs = tabs,
        selectedTab = tab,
        visibleItems = menu
            .filter { if (tab == MOST_ORDERED_TAB) it.isMostOrdered else it.section == tab }
            .sortedByDescending { it.orderCount },
    )
}
