package com.guarafood.app.ui.screens.merchant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.repository.MerchantRepository
import com.guarafood.app.data.repository.errorMessageOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StoreOnboardingState(
    val form: StoreForm = StoreForm(),
    val errors: StoreFormErrors = StoreFormErrors(),
    /** Continua verdadeiro após o sucesso: quem abre o painel é a chegada do novo papel do usuário. */
    val isSaving: Boolean = false,
    val failure: String? = null,
)

class StoreOnboardingViewModel(private val repository: MerchantRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(StoreOnboardingState())
    val uiState: StateFlow<StoreOnboardingState> = _uiState.asStateFlow()

    /** Depois da primeira tentativa, os erros somem conforme os campos são corrigidos. */
    fun onFormChange(form: StoreForm) = _uiState.update {
        it.copy(form = form, errors = if (it.errors.isEmpty) it.errors else form.validate())
    }

    fun onSubmit(ownerId: String) {
        val state = _uiState.value
        if (state.isSaving) return
        val errors = state.form.validate()
        _uiState.update { it.copy(errors = errors, failure = null, isSaving = errors.isEmpty) }
        if (!errors.isEmpty) return

        viewModelScope.launch {
            val failure = errorMessageOf {
                repository.createStore(state.form.toStore(ownerId), state.form.pixKey.trim())
            }
            if (failure != null) _uiState.update { it.copy(isSaving = false, failure = failure) }
        }
    }
}
