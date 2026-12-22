package com.guarafood.app.data.repository

enum class AuthError(val message: String) {
    INVALID_EMAIL("Confira o e-mail digitado."),
    WRONG_CREDENTIALS("E-mail ou senha incorretos."),
    EMAIL_IN_USE("Já existe uma conta com este e-mail. Tente entrar."),
    WEAK_PASSWORD("Escolha uma senha mais forte, com pelo menos 6 caracteres."),
    USER_DISABLED("Esta conta foi desativada. Fale com o GuaraFood."),
    TOO_MANY_REQUESTS("Muitas tentativas. Aguarde alguns minutos e tente de novo."),
    NO_CONNECTION("Sem conexão. Verifique sua internet e tente de novo."),
    METHOD_DISABLED("Esta forma de login não está disponível no momento."),
    OTHER_METHOD("Este e-mail já usa outra forma de login. Entre por ela."),
    GOOGLE_UNAVAILABLE("Não foi possível entrar com o Google. Tente com e-mail e senha."),
    NO_GOOGLE_ACCOUNT("Nenhuma conta Google neste aparelho. Adicione uma ou use e-mail e senha."),
    NOT_CONFIGURED("O login ainda não está disponível nesta versão do app."),
    UNKNOWN("Algo deu errado. Tente de novo em instantes.");

    companion object {
        /** Converte os códigos de FirebaseAuthException. */
        fun fromFirebaseCode(code: String?): AuthError = when (code) {
            "ERROR_INVALID_EMAIL", "ERROR_MISSING_EMAIL" -> INVALID_EMAIL
            // Mesma mensagem nos três casos, para não revelar quais e-mails têm conta.
            "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL" -> WRONG_CREDENTIALS
            "ERROR_EMAIL_ALREADY_IN_USE" -> EMAIL_IN_USE
            "ERROR_WEAK_PASSWORD" -> WEAK_PASSWORD
            "ERROR_USER_DISABLED" -> USER_DISABLED
            "ERROR_TOO_MANY_REQUESTS" -> TOO_MANY_REQUESTS
            "ERROR_OPERATION_NOT_ALLOWED" -> METHOD_DISABLED
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", "ERROR_CREDENTIAL_ALREADY_IN_USE" -> OTHER_METHOD
            else -> UNKNOWN
        }
    }
}

sealed interface AuthResult {
    data object Success : AuthResult
    data class Failure(val error: AuthError) : AuthResult
}
