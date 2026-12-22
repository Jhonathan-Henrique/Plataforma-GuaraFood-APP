package com.guarafood.app.data.repository

import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.StoreVideo
import kotlinx.coroutines.flow.Flow

interface StoreRepository {
    fun observeStores(): Flow<List<Store>>
    fun observeMenuItems(): Flow<List<MenuItem>>
    fun observeVideos(): Flow<List<StoreVideo>>

    /** Consulta a versão mais recente da loja, para conferir a sacola antes do pedido. Falha sem conexão. */
    suspend fun fetchStoreMenu(storeId: String): StoreMenu?
}

data class StoreMenu(val store: Store, val items: List<MenuItem>)
