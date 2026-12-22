package com.guarafood.app.ui.screens.merchant

import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.Store
import com.guarafood.app.ui.components.formatPriceInput
import com.guarafood.app.ui.components.parsePriceCents

// Os limites de tamanho são os mesmos de firestore.rules.

data class StoreForm(
    val name: String = "",
    val category: FoodCategory = FoodCategory.LANCHES,
    val address: String = "",
    val neighborhood: String = "",
    val phone: String = "",
    val minMinutes: String = "",
    val maxMinutes: String = "",
    val deliveryFee: String = "5,00",
    val pixKey: String = "",
) {
    fun validate() = StoreFormErrors(
        name = requiredText(name, 60, "Informe o nome da loja."),
        address = requiredText(address, 120, "Informe a rua e o número."),
        neighborhood = requiredText(neighborhood, 60, "Informe o bairro."),
        phone = if (phone.count { it.isDigit() } in 10..11) null else "Informe o telefone com DDD.",
        time = timeError(),
        deliveryFee = if (parsePriceCents(deliveryFee) == null) "Informe um valor, como 5,00. Use 0 se for grátis." else null,
        pixKey = if (isPixKey(pixKey.trim())) null else "Informe um CPF, CNPJ, e-mail, telefone ou chave aleatória.",
    )

    /** Chamar só depois de [validate]. A loja nasce fechada, para o dono montar o cardápio antes de receber pedidos. */
    fun toStore(ownerId: String) = Store(
        id = "",
        name = name.trim(),
        neighborhood = neighborhood.trim(),
        category = category,
        rating = 0.0,
        reviewCount = 0,
        deliveryMinMinutes = minMinutes.toInt(),
        deliveryMaxMinutes = maxMinutes.toInt(),
        isOpen = false,
        deliveryFeeCents = checkNotNull(parsePriceCents(deliveryFee)),
        ownerId = ownerId,
        address = address.trim(),
        phone = phone.filter { it.isDigit() },
    )

    private fun timeError(): String? {
        val min = minMinutes.toIntOrNull()
        val max = maxMinutes.toIntOrNull()
        return when {
            min == null || max == null || min < 1 -> "Informe o tempo mínimo e o máximo em minutos."
            max < min -> "O tempo máximo não pode ser menor que o mínimo."
            max > MAX_DELIVERY_MINUTES -> "O tempo máximo é de $MAX_DELIVERY_MINUTES minutos."
            else -> null
        }
    }

    private companion object {
        const val MAX_DELIVERY_MINUTES = 240
    }
}

data class StoreFormErrors(
    val name: String? = null,
    val address: String? = null,
    val neighborhood: String? = null,
    val phone: String? = null,
    val time: String? = null,
    val deliveryFee: String? = null,
    val pixKey: String? = null,
) {
    val isEmpty: Boolean get() = this == StoreFormErrors()
}

private val PixEmail = Regex("""[^\s@]+@[^\s@]+\.[^\s@]+""")
private val PixRandomKey = Regex("""[0-9a-fA-F]{8}(-[0-9a-fA-F]{4}){3}-[0-9a-fA-F]{12}""")
private val PixNumber = Regex("""\+?[\d .()/-]+""")

/** Confere só o formato. Se a chave existe e é da loja, quem vai confirmar é o provedor de pagamento (Passo 5). */
internal fun isPixKey(key: String): Boolean = when {
    key.length > 77 -> false
    PixEmail.matches(key) || PixRandomKey.matches(key) -> true
    else -> PixNumber.matches(key) && key.count { it.isDigit() } in 10..14
}

data class MenuItemForm(
    val name: String = "",
    val description: String = "",
    val category: FoodCategory = FoodCategory.LANCHES,
    val section: String = "",
    val price: String = "",
    val promoPrice: String = "",
) {
    constructor(item: MenuItem) : this(
        name = item.name,
        description = item.description,
        category = item.category,
        section = item.section,
        price = formatPriceInput(item.priceCents),
        promoPrice = item.promoPriceCents?.let(::formatPriceInput).orEmpty(),
    )

    fun validate(): MenuItemFormErrors {
        val priceCents = parsePriceCents(price)
        val promoCents = parsePriceCents(promoPrice)
        return MenuItemFormErrors(
            name = requiredText(name, 60, "Informe o nome do item."),
            description = if (description.trim().length > 300) "Use no máximo 300 caracteres." else null,
            section = if (section.trim().length > 40) "Use no máximo 40 caracteres." else null,
            price = if (priceCents == null || priceCents == 0L) "Informe um preço, como 19,90." else null,
            promoPrice = when {
                promoPrice.isBlank() -> null
                promoCents == null || promoCents == 0L -> "Informe um preço, como 17,90, ou deixe vazio."
                priceCents != null && promoCents >= priceCents -> "A promoção precisa ser menor que o preço normal."
                else -> null
            },
        )
    }

    /** Chamar só depois de [validate]. Sem [original], cria um item novo. */
    fun toMenuItem(storeId: String, original: MenuItem?): MenuItem {
        val base = original ?: MenuItem("", storeId, "", "", 0, category)
        return base.copy(
            name = name.trim(),
            description = description.trim(),
            category = category,
            section = section.trim().ifBlank { category.label },
            priceCents = checkNotNull(parsePriceCents(price)),
            promoPriceCents = parsePriceCents(promoPrice),
        )
    }
}

data class MenuItemFormErrors(
    val name: String? = null,
    val description: String? = null,
    val section: String? = null,
    val price: String? = null,
    val promoPrice: String? = null,
) {
    val isEmpty: Boolean get() = this == MenuItemFormErrors()
}

private fun requiredText(value: String, maxLength: Int, message: String): String? = when {
    value.isBlank() -> message
    value.trim().length > maxLength -> "Use no máximo $maxLength caracteres."
    else -> null
}
