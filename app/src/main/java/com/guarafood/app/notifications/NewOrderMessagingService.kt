package com.guarafood.app.notifications

import android.annotation.SuppressLint
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.guarafood.app.data.AppContainer
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

/**
 * O Android inicia este serviço quando chega uma mensagem, mesmo com o app fechado.
 *
 * O lint ainda pede onNewToken, mas onRegistered o substituiu junto com os tokens.
 */
@SuppressLint("MissingFirebaseInstanceTokenRefresh")
class NewOrderMessagingService : FirebaseMessagingService() {

    /** Roda em uma thread própria do Firebase e só vale enquanto não retornar, por isso espera a gravação. */
    override fun onRegistered(installationId: String) {
        try {
            runBlocking {
                withTimeout(SAVE_TIMEOUT_MILLIS) { AppContainer.storeAlertsRepository.saveDevice(installationId) }
            }
        } catch (e: Exception) {
            // Sem internet, por exemplo. O painel registra de novo na próxima vez que for aberto.
            Log.w("StoreAlerts", "Falha ao guardar o aparelho", e)
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val alert = NewOrderAlert.from(message.data) ?: return
        if (AppContainer.storeAlertsRepository.isSignedInAs(alert.ownerId)) alert.show(this)
    }

    private companion object {
        const val SAVE_TIMEOUT_MILLIS = 8_000L
    }
}
