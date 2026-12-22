package com.guarafood.app.data.repository

import com.guarafood.app.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    /** Nulo enquanto a pessoa navega como visitante. */
    val currentUserFlow: StateFlow<User?>

    suspend fun signInWithEmail(email: String, password: String): AuthResult
    suspend fun signUpWithEmail(name: String, email: String, password: String): AuthResult
    suspend fun signInWithGoogle(idToken: String): AuthResult
    suspend fun sendPasswordReset(email: String): AuthResult
    fun signOut()
}

/** Usado quando o app foi compilado sem o google-services.json: todos seguem como visitantes. */
class UnconfiguredAuthRepository : AuthRepository {
    override val currentUserFlow: StateFlow<User?> = MutableStateFlow(null)

    private val notConfigured = AuthResult.Failure(AuthError.NOT_CONFIGURED)

    override suspend fun signInWithEmail(email: String, password: String): AuthResult = notConfigured
    override suspend fun signUpWithEmail(name: String, email: String, password: String): AuthResult = notConfigured
    override suspend fun signInWithGoogle(idToken: String): AuthResult = notConfigured
    override suspend fun sendPasswordReset(email: String): AuthResult = notConfigured
    override fun signOut() = Unit
}
