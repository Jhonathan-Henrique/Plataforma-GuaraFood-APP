package com.guarafood.app.ui.screens.auth

data class AuthFormErrors(
    val name: String? = null,
    val email: String? = null,
    val password: String? = null,
) {
    val isEmpty: Boolean get() = name == null && email == null && password == null
}

object AuthFormValidator {
    /** Mínimo aceito pelo Firebase Auth. */
    const val MIN_PASSWORD_LENGTH = 6

    private val EmailFormat = Regex("""[^\s@]+@[^\s@.]+(\.[^\s@.]+)+""")

    /** Confere só os campos que o [mode] exibe. */
    fun validate(mode: AuthMode, name: String, email: String, password: String) = AuthFormErrors(
        name = if (mode == AuthMode.SIGN_UP) nameError(name) else null,
        email = emailError(email),
        password = if (mode == AuthMode.RESET_PASSWORD) null else passwordError(password),
    )

    private fun nameError(name: String): String? = if (name.isBlank()) "Informe seu nome." else null

    private fun emailError(email: String): String? = when {
        email.isBlank() -> "Informe seu e-mail."
        !EmailFormat.matches(email.trim()) -> "E-mail inválido. Exemplo: nome@email.com"
        else -> null
    }

    private fun passwordError(password: String): String? = when {
        password.isEmpty() -> "Informe sua senha."
        password.length < MIN_PASSWORD_LENGTH -> "A senha tem pelo menos $MIN_PASSWORD_LENGTH caracteres."
        else -> null
    }
}
