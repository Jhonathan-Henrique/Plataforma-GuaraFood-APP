package com.guarafood.app

import com.guarafood.app.data.model.User
import com.guarafood.app.data.repository.AuthRepository
import com.guarafood.app.data.repository.AuthResult
import kotlinx.coroutines.flow.MutableStateFlow

class FakeAuthRepository(
    user: User? = null,
    var nextResult: AuthResult = AuthResult.Success,
) : AuthRepository {
    override val currentUserFlow = MutableStateFlow(user)
    val calls = mutableListOf<String>()

    override suspend fun signInWithEmail(email: String, password: String) = record("signIn $email $password")
    override suspend fun signUpWithEmail(name: String, email: String, password: String) =
        record("signUp $name $email $password")
    override suspend fun signInWithGoogle(idToken: String) = record("google $idToken")
    override suspend fun sendPasswordReset(email: String) = record("reset $email")
    override fun signOut() {
        currentUserFlow.value = null
    }

    private fun record(call: String): AuthResult {
        calls += call
        return nextResult
    }
}
