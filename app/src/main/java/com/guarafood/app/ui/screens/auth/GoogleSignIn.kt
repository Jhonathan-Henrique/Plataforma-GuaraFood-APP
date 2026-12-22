package com.guarafood.app.ui.screens.auth

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.guarafood.app.BuildConfig
import com.guarafood.app.data.repository.AuthError

private const val TAG = "GoogleSignIn"

/** Abre a escolha de conta do Google. Precisa do contexto da Activity para exibir a janela do sistema. */
suspend fun requestGoogleIdToken(activityContext: Context): GoogleTokenResult {
    if (!BuildConfig.FIREBASE_ENABLED) return GoogleTokenResult.Failed(AuthError.NOT_CONFIGURED)
    if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isEmpty()) {
        Log.w(TAG, "google-services.json sem cliente OAuth Web: ative o Google no Firebase e baixe o arquivo de novo.")
        return GoogleTokenResult.Failed(AuthError.METHOD_DISABLED)
    }

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build())
        .build()
    return try {
        val credential = CredentialManager.create(activityContext).getCredential(activityContext, request).credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            GoogleTokenResult.Token(GoogleIdTokenCredential.createFrom(credential.data).idToken)
        } else {
            GoogleTokenResult.Failed(AuthError.GOOGLE_UNAVAILABLE)
        }
    } catch (_: GetCredentialCancellationException) {
        GoogleTokenResult.Cancelled
    } catch (_: NoCredentialException) {
        GoogleTokenResult.Failed(AuthError.NO_GOOGLE_ACCOUNT)
    } catch (e: GetCredentialException) {
        Log.w(TAG, "Falha ao obter a conta Google", e)
        GoogleTokenResult.Failed(AuthError.GOOGLE_UNAVAILABLE)
    } catch (e: GoogleIdTokenParsingException) {
        Log.w(TAG, "Resposta do Google inválida", e)
        GoogleTokenResult.Failed(AuthError.GOOGLE_UNAVAILABLE)
    }
}

/** Ao sair, esquece a conta escolhida para o próximo login perguntar de novo. */
suspend fun clearGoogleAccountChoice(context: Context) {
    try {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    } catch (e: ClearCredentialException) {
        Log.w(TAG, "Não foi possível limpar a conta Google", e)
    }
}
