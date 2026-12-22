package com.guarafood.app.data.model

/** Os nomes são gravados no Firestore e conferidos em firestore.rules. */
enum class UserRole(val label: String) {
    CUSTOMER("Cliente"),
    MERCHANT("Lojista"),
}

data class User(
    val id: String,
    val name: String,
    val email: String,
    val role: UserRole = UserRole.CUSTOMER,
    /** Loja administrada; preenchido só para lojistas. */
    val storeId: String? = null,
)
