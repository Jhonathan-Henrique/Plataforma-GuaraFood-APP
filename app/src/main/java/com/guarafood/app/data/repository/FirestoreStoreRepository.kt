package com.guarafood.app.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreVideo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.tasks.await

internal object Collections {
    const val USERS = "users"
    const val STORES = "stores"
    const val MENU_ITEMS = "menuItems"
    const val ORDERS = "orders"
    const val DEVICES = "devices"
}

/** Lojas e cardápios vistos pelos clientes. */
class FirestoreStoreRepository(private val db: FirebaseFirestore) : StoreRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val stores = db.collection(Collections.STORES).snapshots()
        .map { snapshot -> snapshot.documents.mapNotNull { storeFromFirestore(it.id, it.data.orEmpty()) } }
        .sharedOrEmpty()

    private val availableItems = db.collectionGroup(Collections.MENU_ITEMS).snapshots()
        .map { snapshot ->
            snapshot.documents.mapNotNull { menuItemFromFirestore(it.id, it.data.orEmpty()) }.filter { it.isAvailable }
        }
        .sharedOrEmpty()

    override fun observeStores(): Flow<List<Store>> = stores

    override fun observeMenuItems(): Flow<List<MenuItem>> = availableItems

    override fun observeVideos(): Flow<List<StoreVideo>> = availableItems.map { items ->
        items.filter { it.videoUrl != null }.map { StoreVideo("video-${it.id}", it.storeId, it.id, it.name) }
    }

    override suspend fun fetchStoreMenu(storeId: String): StoreMenu? {
        val document = db.collection(Collections.STORES).document(storeId)
        val store = document.get(Source.SERVER).await().let { storeFromFirestore(it.id, it.data.orEmpty()) }
        val items = document.collection(Collections.MENU_ITEMS).get(Source.SERVER).await()
            .documents.mapNotNull { menuItemFromFirestore(it.id, it.data.orEmpty()) }
        return store?.let { StoreMenu(it, items) }
    }

    /** Várias telas usam a mesma consulta. Se ela falhar, mostra a lista vazia e tenta de novo. */
    private fun <T> Flow<List<T>>.sharedOrEmpty(): Flow<List<T>> = retryWhen { cause, _ ->
        Log.w("GuaraFoodData", "Falha ao carregar lojas ou cardápios", cause)
        emit(emptyList())
        delay(RETRY_DELAY_MILLIS)
        true
    }.shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    private companion object {
        const val RETRY_DELAY_MILLIS = 10_000L
    }
}
