package com.guarafood.app.data.model

enum class DeliveryType(val label: String) {
    ENTREGA("Entrega"),
    RETIRADA("Retirada"),
}

data class SelectedOption(val option: MenuOption, val quantity: Int) {
    val totalCents: Long get() = option.priceCents * quantity
}

data class CartLine(
    val item: MenuItem,
    val options: List<SelectedOption> = emptyList(),
    val note: String = "",
    val quantity: Int = 1,
) {
    /** Linhas com o mesmo item, adicionais e observação são a mesma linha da sacola. */
    val key: String = buildString {
        append(item.id)
        options.sortedBy { it.option.id }.forEach { append("|${it.option.id}x${it.quantity}") }
        append("|").append(note)
    }

    val unitPriceCents: Long get() = item.currentPriceCents + options.sumOf { it.totalCents }
    val totalCents: Long get() = unitPriceCents * quantity
}

/** Sacola de uma única loja, já que cada pedido sai de um só lugar. */
data class Cart(
    val store: Store? = null,
    val lines: List<CartLine> = emptyList(),
    val deliveryType: DeliveryType = DeliveryType.ENTREGA,
    val deliveryAddress: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.PIX,
) {
    val isEmpty: Boolean get() = lines.isEmpty()
    val itemCount: Int get() = lines.sumOf { it.quantity }
    val subtotalCents: Long get() = lines.sumOf { it.totalCents }

    val deliveryFeeCents: Long
        get() = if (isEmpty || deliveryType == DeliveryType.RETIRADA) 0 else store?.deliveryFeeCents ?: 0

    val totalCents: Long get() = subtotalCents + deliveryFeeCents

    /** Paga pela loja sobre o subtotal; não entra no total do cliente. */
    fun commissionCents(nowMillis: Long): Long =
        if (isEmpty) 0 else CommissionPolicy.commissionCents(subtotalCents, store?.isCommissionFree(nowMillis) == true)

    fun hasItemsFromAnotherStore(storeId: String): Boolean = !isEmpty && store?.id != storeId

    /** Se a sacola for de outra loja, começa uma nova. A confirmação cabe a quem chama. */
    fun add(store: Store, line: CartLine): Cart {
        val current = if (hasItemsFromAnotherStore(store.id)) emptyList() else lines
        val existing = current.find { it.key == line.key }
        val updated = if (existing == null) {
            current + line
        } else {
            current.map { if (it.key == line.key) it.withQuantity(it.quantity + line.quantity) else it }
        }
        return copy(store = store, lines = updated)
    }

    fun changeQuantity(lineKey: String, quantity: Int): Cart =
        copy(lines = lines.map { if (it.key == lineKey) it.withQuantity(quantity) else it })

    /** Traz preços e disponibilidade atuais; itens pausados ou apagados pela loja saem da sacola. */
    fun refreshedWith(store: Store, menu: List<MenuItem>): Cart {
        val availableItems = menu.filter { it.isAvailable }.associateBy { it.id }
        val updatedLines = lines.mapNotNull { line ->
            val item = availableItems[line.item.id] ?: return@mapNotNull null
            val optionsById = item.options.associateBy { it.id }
            line.copy(
                item = item,
                options = line.options.mapNotNull { old -> optionsById[old.option.id]?.let { old.copy(option = it) } },
            )
        }
        return copy(store = store, lines = updatedLines)
    }

    fun remove(lineKey: String): Cart {
        val remaining = lines.filterNot { it.key == lineKey }
        return if (remaining.isEmpty()) Cart() else copy(lines = remaining)
    }

    private fun CartLine.withQuantity(value: Int) = copy(quantity = value.coerceIn(1, MAX_LINE_QUANTITY))

    companion object {
        const val MAX_LINE_QUANTITY = 99
    }
}
