package com.guarafood.app.data.model

/** Adicional ou ajuste do item. Ajustes sem custo, como "Sem cebola", usam [priceCents] zero. */
data class MenuOption(
    val id: String,
    val name: String,
    val priceCents: Long,
    val maxQuantity: Int = 3,
)

/** Preços sempre em centavos, para não acumular erro de arredondamento. */
data class MenuItem(
    val id: String,
    val storeId: String,
    val name: String,
    val description: String,
    val priceCents: Long,
    val category: FoodCategory,
    val orderCount: Int = 0,
    /** Aba do cardápio da loja, como "Hambúrgueres" ou "Combos". */
    val section: String = category.label,
    val promoPriceCents: Long? = null,
    val options: List<MenuOption> = emptyList(),
    val emoji: String = category.emoji,
    /** Falso quando o lojista pausa o item; os clientes deixam de vê-lo. */
    val isAvailable: Boolean = true,
    val photoUrl: String? = null,
    val videoUrl: String? = null,
) {
    val isMostOrdered: Boolean get() = orderCount >= MOST_ORDERED_THRESHOLD

    /** Preço cobrado de fato: o promocional, quando existe. */
    val currentPriceCents: Long get() = promoPriceCents ?: priceCents

    private companion object {
        const val MOST_ORDERED_THRESHOLD = 100
    }
}
