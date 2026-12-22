package com.guarafood.app.data.repository

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.guarafood.app.data.model.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

/**
 * O próprio Firebase guarda a sessão no aparelho, então o usuário continua logado ao reabrir o app.
 * O papel (cliente ou lojista) e a loja vêm do documento users/{uid} do Firestore, criado no primeiro login.
 */
class FirebaseAuthRepository(private val auth: FirebaseAuth, private val db: FirebaseFirestore) : AuthRepository {

    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUserFlow: StateFlow<User?> = _currentUser.asStateFlow()

    /** O Firebase anuncia o login antes de o nome ser gravado; o cadastro só é publicado completo. */
    @Volatile
    private var isSigningUp = false

    private var profileListener: ListenerRegistration? = null

    init {
        auth.setLanguageCode("pt-BR") // idioma dos e-mails enviados pelo Firebase
        publishCurrentUser() // sem esperar o aviso abaixo, para o app já abrir com a sessão
        auth.addAuthStateListener { if (!isSigningUp) publishCurrentUser() }
    }

    override suspend fun signInWithEmail(email: String, password: String): AuthResult = authCall {
        auth.signInWithEmailAndPassword(email, password).await()
    }

    override suspend fun signUpWithEmail(name: String, email: String, password: String): AuthResult = authCall {
        isSigningUp = true
        try {
            val user = auth.createUserWithEmailAndPassword(email, password).await().user
            // A conta já existe neste ponto: se só o nome falhar, o cadastro continua valendo.
            authCall {
                user?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build())?.await()
            }
        } finally {
            isSigningUp = false
            publishCurrentUser()
        }
    }

    override suspend fun signInWithGoogle(idToken: String): AuthResult = authCall {
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    override suspend fun sendPasswordReset(email: String): AuthResult {
        val result = authCall { auth.sendPasswordResetEmail(email).await() }
        // Conta inexistente conta como sucesso, para não revelar quais e-mails têm cadastro.
        return if (result == AuthResult.Failure(AuthError.WRONG_CREDENTIALS)) AuthResult.Success else result
    }

    override fun signOut() = auth.signOut()

    private fun publishCurrentUser() {
        val user = auth.currentUser?.toUser()
        if (user != null && user.id == _currentUser.value?.id) return // já acompanha o perfil desta pessoa
        profileListener?.remove()
        _currentUser.value = user
        profileListener = user?.let(::listenToProfile)
    }

    private fun listenToProfile(user: User): ListenerRegistration {
        var hasTriedToCreate = false
        return db.collection(Collections.USERS).document(user.id).addSnapshotListener { document, error ->
            when {
                document == null -> Log.w(TAG, "Falha ao ler o perfil", error)
                document.exists() -> _currentUser.value = user.withProfile(document.data.orEmpty())
                // Só o servidor pode afirmar que o perfil não existe; o cache pode estar apenas vazio.
                !document.metadata.isFromCache && !hasTriedToCreate -> {
                    hasTriedToCreate = true
                    document.reference.set(user.toFirestore())
                        .addOnFailureListener { Log.w(TAG, "Falha ao criar o perfil", it) }
                }
            }
        }
    }

    private suspend fun authCall(block: suspend () -> Unit): AuthResult = try {
        block()
        AuthResult.Success
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Falha no Firebase Auth", e)
        AuthResult.Failure(e.toAuthError())
    }

    private fun Exception.toAuthError(): AuthError = when (this) {
        is FirebaseNetworkException -> AuthError.NO_CONNECTION
        is FirebaseTooManyRequestsException -> AuthError.TOO_MANY_REQUESTS
        is FirebaseAuthException -> AuthError.fromFirebaseCode(errorCode)
        else -> AuthError.UNKNOWN
    }

    private fun FirebaseUser.toUser(): User {
        val email = email.orEmpty()
        return User(
            id = uid,
            name = displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@").ifBlank { "Cliente" },
            email = email,
        )
    }

    private companion object {
        const val TAG = "FirebaseAuthRepository"
    }
}
