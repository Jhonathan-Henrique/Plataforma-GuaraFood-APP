package com.guarafood.app.ui.screens.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreRankingOrder
import com.guarafood.app.data.repository.StoreRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.text.Normalizer

class SearchViewModel(repository: StoreRepository) : ViewModel() {

    var query by mutableStateOf("")
        private set

    val results: StateFlow<List<Store>> = combine(
        repository.observeStores(),
        repository.observeMenuItems(),
        snapshotFlow { query },
        ::searchStores,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onQueryChange(value: String) {
        query = value
    }
}

/** Busca por nome da loja, categoria ou item do cardápio, ignorando acentos e maiúsculas. */
internal fun searchStores(stores: List<Store>, items: List<MenuItem>, query: String): List<Store> {
    val term = query.normalized()
    val storeIdsByItem = items.filter { term in it.name.normalized() }.mapTo(mutableSetOf()) { it.storeId }
    return stores
        .filter { term in it.name.normalized() || term in it.category.label.normalized() || it.id in storeIdsByItem }
        .sortedWith(StoreRankingOrder)
}

private val Accents = Regex("\\p{Mn}+")

private fun String.normalized(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(Accents, "").lowercase()
