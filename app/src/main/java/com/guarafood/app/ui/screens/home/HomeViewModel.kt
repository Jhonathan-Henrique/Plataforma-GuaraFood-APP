package com.guarafood.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreRankingOrder
import com.guarafood.app.data.repository.StoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class PopularItem(val item: MenuItem, val storeName: String)

data class HomeUiState(
    val selectedCategory: FoodCategory? = null,
    val mostOrdered: List<PopularItem> = emptyList(),
    val ranking: List<Store> = emptyList(),
)

class HomeViewModel(repository: StoreRepository) : ViewModel() {

    private val selectedCategory = MutableStateFlow<FoodCategory?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.observeStores(),
        repository.observeMenuItems(),
        selectedCategory,
        ::buildHomeUiState,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /** Tocar de novo na categoria ativa remove o filtro. */
    fun onCategoryClick(category: FoodCategory) {
        selectedCategory.update { current -> if (current == category) null else category }
    }
}

internal fun buildHomeUiState(
    stores: List<Store>,
    menuItems: List<MenuItem>,
    category: FoodCategory?,
): HomeUiState {
    val storesById = stores.associateBy { it.id }
    val visibleItems = menuItems.filter { category == null || it.category == category }
    val storeIdsWithCategory = visibleItems.mapTo(mutableSetOf()) { it.storeId }

    return HomeUiState(
        selectedCategory = category,
        mostOrdered = visibleItems
            .sortedByDescending { it.orderCount }
            .take(MOST_ORDERED_LIMIT)
            .mapNotNull { item -> storesById[item.storeId]?.let { PopularItem(item, it.name) } },
        ranking = stores
            .filter { category == null || it.category == category || it.id in storeIdsWithCategory }
            .sortedWith(StoreRankingOrder),
    )
}

private const val MOST_ORDERED_LIMIT = 6
