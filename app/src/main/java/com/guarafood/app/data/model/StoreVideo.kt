package com.guarafood.app.data.model

/** Vídeo curto do cardápio. Ainda não tem arquivo: o player apenas simula a reprodução. */
data class StoreVideo(
    val id: String,
    val storeId: String,
    val menuItemId: String,
    val title: String,
    val durationSeconds: Int = 6,
)
