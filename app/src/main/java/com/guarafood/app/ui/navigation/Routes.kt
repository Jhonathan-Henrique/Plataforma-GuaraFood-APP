package com.guarafood.app.ui.navigation

object Routes {
    const val HOME = "inicio"
    const val SEARCH = "busca"
    const val ORDERS = "pedidos"
    const val PROFILE = "perfil"
    const val CART = "sacola"
    const val STORE_ONBOARDING = "seja-parceiro"
    const val MERCHANT = "painel"

    const val ARG_STORE_ID = "storeId"
    const val STORE = "loja/{$ARG_STORE_ID}"

    fun store(storeId: String) = "loja/$storeId"
}
