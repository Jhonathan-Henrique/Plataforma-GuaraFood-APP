package com.guarafood.app.data.repository

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/** Grava por transação pelo mesmo motivo de [FirestoreOrderRepository]: falhar na hora se não houver internet. */
class FirestoreMerchantRepository(private val db: FirebaseFirestore) : MerchantRepository {

    private val stores = db.collection(Collections.STORES)

    override suspend fun createStore(store: Store, pixKey: String) {
        val document = stores.document()
        val owner = db.collection(Collections.USERS).document(store.ownerId)
        db.runTransaction { transaction ->
            transaction.set(document, store.toFirestore() + ("createdAt" to FieldValue.serverTimestamp()))
            transaction.set(payout(document.id), mapOf("pixKey" to pixKey))
            transaction.update(owner, "role", UserRole.MERCHANT.name, "storeId", document.id)
        }.await()
    }

    override fun observeStore(storeId: String): Flow<Store?> =
        stores.document(storeId).snapshots().map { storeFromFirestore(it.id, it.data.orEmpty()) }

    override fun observePixKey(storeId: String): Flow<String?> =
        payout(storeId).snapshots().map { it.getString("pixKey") }

    override suspend fun setStoreOpen(storeId: String, isOpen: Boolean) {
        db.runTransaction { it.update(stores.document(storeId), "isOpen", isOpen) }.await()
    }

    override fun observeMenu(storeId: String): Flow<List<MenuItem>> = menu(storeId).snapshots()
        .map { snapshot -> snapshot.documents.mapNotNull { menuItemFromFirestore(it.id, it.data.orEmpty()) } }

    override suspend fun saveMenuItem(item: MenuItem) {
        db.runTransaction { transaction ->
            if (item.id.isEmpty()) {
                transaction.set(menu(item.storeId).document(), item.toFirestore())
            } else {
                // A contagem de pedidos não pertence ao formulário e pode ter mudado desde que ele abriu.
                transaction.update(menu(item.storeId).document(item.id), item.toFirestore() - "orderCount")
            }
        }.await()
    }

    override suspend fun setItemAvailable(item: MenuItem, isAvailable: Boolean) {
        db.runTransaction { it.update(menu(item.storeId).document(item.id), "isAvailable", isAvailable) }.await()
    }

    private fun menu(storeId: String) = stores.document(storeId).collection(Collections.MENU_ITEMS)

    /** Fica fora do documento da loja, que é público, porque a chave Pix pode ser um CPF ou telefone. */
    private fun payout(storeId: String) = stores.document(storeId).collection("private").document("payout")
}
