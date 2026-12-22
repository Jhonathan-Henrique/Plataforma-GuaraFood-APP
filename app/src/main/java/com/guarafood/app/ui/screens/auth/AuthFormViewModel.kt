package com.guarafood.app.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.guarafood.app.data.repository.AuthError
import com.guarafood.app.data.repository.AuthRepository
import com.guarafood.app.data.repository.AuthResult
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { OPTIONS, SIGN_IN, SIGN_UP, RESET_PASSWORD }

data class AuthFormState(
    val mode: AuthMode = AuthMode.OPTIONS,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val errors: AuthFormErrors = AuthFormErrors(),
    val isLoading: Boolean = false,
    /** Falha devolvida pelo servidor, exibida acima do botão. */
    val failure: String? = null,
    val info: String? = null,
)

/** Após um login bem-sucedido, quem fecha o modal é a mudança em [AuthRepository.currentUserFlow]. */
class AuthFormViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthFormState())
    val uiState: StateFlow<AuthFormState> = _uiState.asStateFlow()

    private var submission: Job? = null

    /** Mantém nome e e-mail ao alternar entre Entrar e Criar conta, mas nunca a senha. */
    fun onModeChange(mode: AuthMode) = _uiState.update {
        AuthFormState(mode = mode, name = it.name, email = it.email)
    }

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value, errors = it.errors.copy(name = null)) }

    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value, errors = it.errors.copy(email = null)) }

    fun onPasswordChange(value: String) =
        _uiState.update { it.copy(password = value, errors = it.errors.copy(password = null)) }

    fun onSubmit() {
        val form = _uiState.value
        if (form.isLoading || form.mode == AuthMode.OPTIONS) return

        val errors = AuthFormValidator.validate(form.mode, form.name, form.email, form.password)
        _uiState.update { it.copy(errors = errors, failure = null, info = null) }
        if (!errors.isEmpty) return

        val email = form.email.trim()
        submit {
            when (form.mode) {
                AuthMode.SIGN_UP -> repository.signUpWithEmail(form.name.trim(), email, form.password)
                AuthMode.RESET_PASSWORD -> repository.sendPasswordReset(email).also { result ->
                    if (result == AuthResult.Success) showResetSent(email)
                }
                else -> repository.signInWithEmail(email, form.password)
            }
        }
    }

    fun onGoogleStart() = _uiState.update { it.copy(isLoading = true, failure = null, info = null) }

    fun onGoogleResult(result: GoogleTokenResult) {
        when (result) {
            is GoogleTokenResult.Token -> submit { repository.signInWithGoogle(result.idToken) }
            is GoogleTokenResult.Failed -> _uiState.update { it.copy(isLoading = false, failure = result.error.message) }
            GoogleTokenResult.Cancelled -> _uiState.update { it.copy(isLoading = false) }
        }
    }

    /** Descarta tudo o que foi digitado; usado ao fechar o modal. */
    fun reset() {
        submission?.cancel()
        _uiState.value = AuthFormState()
    }

    private fun submit(call: suspend () -> AuthResult) {
        _uiState.update { it.copy(isLoading = true) }
        submission = viewModelScope.launch {
            val failure = (call() as? AuthResult.Failure)?.error
            _uiState.update { it.copy(isLoading = false, failure = failure?.message) }
        }
    }

    private fun showResetSent(email: String) {
        _uiState.value = AuthFormState(
            mode = AuthMode.SIGN_IN,
            email = email,
            info = "Se houver uma conta com $email, você vai receber um link para criar uma nova senha.",
        )
    }
}

sealed interface GoogleTokenResult {
    data class Token(val idToken: String) : GoogleTokenResult
    data class Failed(val error: AuthError) : GoogleTokenResult
    data object Cancelled : GoogleTokenResult
}
