package com.guarafood.app.ui.screens.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.CartLine
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.SelectedOption
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.repository.CartRepository
import com.guarafood.app.data.repository.StoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MenuItemSheetState(
    val item: MenuItem,
    val store: Store,
    val optionQuantities: Map<String, Int> = emptyMap(),
    val note: String = "",
    val quantity: Int = 1,
    /** Nome da loja cuja sacola será esvaziada; não nulo enquanto se espera a confirmação. */
    val storeToReplace: String? = null,
) {
    fun quantityOf(option: MenuOption): Int = optionQuantities[option.id] ?: 0

    fun withOption(option: MenuOption, quantity: Int): MenuItemSheetState =
        copy(optionQuantities = optionQuantities + (option.id to quantity.coerceIn(0, option.maxQuantity)))

    fun toCartLine() = CartLine(
        item = item,
        options = item.options.filter { quantityOf(it) > 0 }.map { SelectedOption(it, quantityOf(it)) },
        note = note.trim(),
        quantity = quantity,
    )
}

/** Guarda as escolhas do produto aberto, seja qual for a tela que o abriu. */
class MenuItemSheetViewModel(
    private val storeRepository: StoreRepository,
    private val cartRepository: CartRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<MenuItemSheetState?>(null)

    /** Nulo quando não há produto aberto. */
    val uiState: StateFlow<MenuItemSheetState?> = _uiState.asStateFlow()

    fun open(itemId: String) {
        viewModelScope.launch {
            val item = storeRepository.observeMenuItems().first().find { it.id == itemId } ?: return@launch
            val store = storeRepository.observeStores().first().find { it.id == item.storeId } ?: return@launch
            _uiState.value = MenuItemSheetState(item, store)
        }
    }

    fun close() {
        _uiState.value = null
    }

    fun onOptionChange(option: MenuOption, quantity: Int) = _uiState.update { it?.withOption(option, quantity) }

    fun onNoteChange(note: String) = _uiState.update { it?.copy(note = note.take(MAX_NOTE_LENGTH)) }

    fun onQuantityChange(quantity: Int) =
        _uiState.update { it?.copy(quantity = quantity.coerceIn(1, Cart.MAX_LINE_QUANTITY)) }

    fun onAddClick() {
        val state = _uiState.value ?: return
        val cart = cartRepository.cart.value
        if (cart.hasItemsFromAnotherStore(state.store.id)) {
            _uiState.value = state.copy(storeToReplace = cart.store?.name.orEmpty())
        } else {
            addAndClose(state)
        }
    }

    fun onReplaceConfirm() {
        _uiState.value?.let(::addAndClose)
    }

    fun onReplaceCancel() = _uiState.update { it?.copy(storeToReplace = null) }

    private fun addAndClose(state: MenuItemSheetState) {
        cartRepository.add(state.store, state.toCartLine())
        close()
    }

    companion object {
        const val MAX_NOTE_LENGTH = 140
    }
}
