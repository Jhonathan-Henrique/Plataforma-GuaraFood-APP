package com.guarafood.app.data.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** Liga este aparelho aos alertas de "Novo Pedido!" da loja. */
interface StoreAlertsRepository {
    /** Chamado sempre que o lojista abre o painel; repetir não tem custo. */
    fun enable()

    /** Chamado quando a pessoa sai da conta. */
    fun disable()

    /** Guarda na loja da conta atual o id que o Firebase deu a este aparelho. */
    suspend fun saveDevice(installationId: String)

    /** Um alerta só pode aparecer se a conta aberta no aparelho ainda for a dona da loja. */
    fun isSignedInAs(ownerId: String?): Boolean
}

/** Usado sem Firebase. */
class NoStoreAlertsRepository : StoreAlertsRepository {
    override fun enable() = Unit
    override fun disable() = Unit
    override suspend fun saveDevice(installationId: String) = Unit
    override fun isSignedInAs(ownerId: String?): Boolean = false
}

/**
 * Usa o id de instalação do Firebase, que substituiu os antigos tokens do FCM. Os aparelhos ficam em
 * stores/{loja}/devices, e a função notifyNewOrder envia o alerta a todos eles.
 */
class FirebaseStoreAlertsRepository(
    private val messaging: FirebaseMessaging,
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore,
) : StoreAlertsRepository {

    /** isAutoInitEnabled espera pelo id do aparelho e fecha o app se for chamado na thread da tela. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    /** Um por vez, para que sair da conta logo depois de abrir o painel termine com os alertas desligados. */
    private val mutex = Mutex()

    /** O registro termina em NewOrderMessagingService.onRegistered, agora e sempre que o Firebase trocar o id. */
    override fun enable() = launchLogging("Falha ao ativar os alertas") {
        messaging.isAutoInitEnabled = true
        messaging.register().await()
    }

    override fun disable() = launchLogging("Falha ao desativar os alertas") {
        if (messaging.isAutoInitEnabled) { // desligado: nunca foi ativado, é uma conta de cliente
            messaging.isAutoInitEnabled = false
            messaging.unregister().await()
        }
    }

    /** Sem alertas o painel continua funcionando, então uma falha aqui só vai para o log. */
    private fun launchLogging(failureMessage: String, block: suspend () -> Unit) {
        scope.launch {
            mutex.withLock {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, failureMessage, e)
                }
            }
        }
    }

    override suspend fun saveDevice(installationId: String) {
        val userId = auth.currentUser?.uid ?: return
        val storeId = db.collection(Collections.USERS).document(userId).get().await().getString("storeId") ?: return
        db.collection(Collections.STORES).document(storeId).collection(Collections.DEVICES).document(installationId)
            .set(mapOf("updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override fun isSignedInAs(ownerId: String?): Boolean = ownerId != null && auth.currentUser?.uid == ownerId

    private companion object {
        const val TAG = "StoreAlerts"
    }
}
