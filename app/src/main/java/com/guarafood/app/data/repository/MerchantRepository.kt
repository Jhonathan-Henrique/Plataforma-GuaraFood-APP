package com.guarafood.app.data.repository

import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Operações do dono da loja. As gravações lançam exceção quando falham; veja [errorMessageOf]. */
interface MerchantRepository {
    /** Cria a loja de [Store.ownerId] e torna essa pessoa lojista, tudo ou nada. O id é gerado aqui. */
    suspend fun createStore(store: Store, pixKey: String)
    fun observeStore(storeId: String): Flow<Store?>
    fun observePixKey(storeId: String): Flow<String?>
    suspend fun setStoreOpen(storeId: String, isOpen: Boolean)

    /** Inclui os itens pausados. */
    fun observeMenu(storeId: String): Flow<List<MenuItem>>

    /** Cria o item quando [MenuItem.id] está vazio. */
    suspend fun saveMenuItem(item: MenuItem)
    suspend fun setItemAvailable(item: MenuItem, isAvailable: Boolean)
}

/** Usado sem Firebase e nos testes. Não muda o papel do usuário, que sem Firebase não existe. */
class InMemoryMerchantRepository : MerchantRepository {
    private val stores = MutableStateFlow<Map<String, Store>>(emptyMap())
    private val pixKeys = MutableStateFlow<Map<String, String>>(emptyMap())
    private val items = MutableStateFlow<List<MenuItem>>(emptyList())

    override suspend fun createStore(store: Store, pixKey: String) {
        val id = "loja-${store.ownerId}"
        pixKeys.update { it + (id to pixKey) }
        stores.update { it + (id to store.copy(id = id)) }
    }

    override fun observeStore(storeId: String): Flow<Store?> = stores.map { it[storeId] }

    override fun observePixKey(storeId: String): Flow<String?> = pixKeys.map { it[storeId] }

    override suspend fun setStoreOpen(storeId: String, isOpen: Boolean) = stores.update { current ->
        current.mapValues { (id, store) -> if (id == storeId) store.copy(isOpen = isOpen) else store }
    }

    override fun observeMenu(storeId: String): Flow<List<MenuItem>> =
        items.map { list -> list.filter { it.storeId == storeId } }

    override suspend fun saveMenuItem(item: MenuItem) = items.update { list ->
        if (item.id.isEmpty()) {
            list + item.copy(id = "item-${list.size + 1}")
        } else {
            list.map { if (it.id == item.id) item else it }
        }
    }

    override suspend fun setItemAvailable(item: MenuItem, isAvailable: Boolean) =
        saveMenuItem(item.copy(isAvailable = isAvailable))
}
