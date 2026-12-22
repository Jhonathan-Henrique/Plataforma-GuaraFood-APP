package com.guarafood.app.data.model

data class Store(
    val id: String,
    val name: String,
    val neighborhood: String,
    val category: FoodCategory,
    val rating: Double,
    val reviewCount: Int,
    val deliveryMinMinutes: Int,
    val deliveryMaxMinutes: Int,
    val isOpen: Boolean,
    val deliveryFeeCents: Long = 500,
    val ownerId: String = "",
    val address: String = "",
    val phone: String = "",
    val createdAtMillis: Long? = null,
    /** Isenção de comissão concedida à parte pelo GuaraFood; o lojista não consegue mudar. */
    val promoFreeUntilMillis: Long? = null,
) {
    /** Fim da comissão grátis: 30 dias após a criação ou a promoção, o que terminar depois. Nulo se nunca houve. */
    val commissionFreeUntilMillis: Long?
        get() = listOfNotNull(createdAtMillis?.plus(CommissionPolicy.FREE_TRIAL_DAYS * DAY_MILLIS), promoFreeUntilMillis)
            .maxOrNull()

    fun isCommissionFree(nowMillis: Long): Boolean = commissionFreeUntilMillis.let { it != null && nowMillis < it }

    private companion object {
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}

/** Maior nota primeiro; empate vai para quem tem mais avaliações e, depois, para a entrega mais rápida. */
val StoreRankingOrder: Comparator<Store> =
    compareByDescending<Store> { it.rating }
        .thenByDescending { it.reviewCount }
        .thenBy { it.deliveryMaxMinutes }
        .thenBy { it.deliveryMinMinutes }
