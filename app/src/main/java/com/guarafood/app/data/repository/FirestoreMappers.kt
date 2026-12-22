package com.guarafood.app.data.repository

import com.google.firebase.Timestamp
import com.guarafood.app.data.model.Cart
import com.guarafood.app.data.model.DeliveryType
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.MenuItem
import com.guarafood.app.data.model.MenuOption
import com.guarafood.app.data.model.Order
import com.guarafood.app.data.model.OrderItem
import com.guarafood.app.data.model.OrderItemOption
import com.guarafood.app.data.model.OrderStatus
import com.guarafood.app.data.model.PaymentMethod
import com.guarafood.app.data.model.Store
import com.guarafood.app.data.model.User
import com.guarafood.app.data.model.UserRole

// Conversão entre os modelos e os documentos do Firestore. Todo valor em dinheiro é gravado em centavos.
// Ao mudar um campo aqui, confira também firestore.rules e functions/src/domain/documents.ts. Documentos incompletos viram nulo e são ignorados.

internal typealias FirestoreData = Map<String, Any?>

internal fun User.toFirestore(): FirestoreData = mapOf("name" to name, "email" to email, "role" to role.name)

/** O que a função createOrder recebe. Preços ficam de fora de propósito: o servidor usa os do cardápio. */
internal fun Cart.toOrderRequest(requestId: String): FirestoreData = mapOf(
    "requestId" to requestId,
    "storeId" to store?.id,
    "items" to lines.map { line ->
        mapOf(
            "id" to line.item.id,
            "quantity" to line.quantity,
            "options" to line.options.map { mapOf("id" to it.option.id, "quantity" to it.quantity) },
            "note" to line.note,
        )
    },
    "deliveryType" to deliveryType.name,
    "address" to deliveryAddress.trim(),
    "paymentMethod" to paymentMethod.name,
)

/** O documento completa os dados do Firebase Auth, que não conhece papel nem loja. */
internal fun User.withProfile(data: FirestoreData): User = copy(
    name = data.text("name").ifBlank { name },
    role = data.enum<UserRole>("role") ?: UserRole.CUSTOMER,
    storeId = data["storeId"] as? String,
)

/** Sem as datas: "createdAt" é a hora do servidor e a promoção não pode ser gravada pelo app. */
internal fun Store.toFirestore(): FirestoreData = mapOf(
    "ownerId" to ownerId,
    "name" to name,
    "neighborhood" to neighborhood,
    "address" to address,
    "phone" to phone,
    "category" to category.name,
    "rating" to rating,
    "reviewCount" to reviewCount,
    "deliveryMinMinutes" to deliveryMinMinutes,
    "deliveryMaxMinutes" to deliveryMaxMinutes,
    "deliveryFee" to deliveryFeeCents,
    "isOpen" to isOpen,
)

internal fun storeFromFirestore(id: String, data: FirestoreData): Store? {
    return Store(
        id = id,
        name = data.text("name").ifBlank { return null },
        neighborhood = data.text("neighborhood"),
        category = data.enum<FoodCategory>("category") ?: return null,
        rating = (data["rating"] as? Number)?.toDouble() ?: 0.0,
        reviewCount = data.int("reviewCount") ?: 0,
        deliveryMinMinutes = data.int("deliveryMinMinutes") ?: return null,
        deliveryMaxMinutes = data.int("deliveryMaxMinutes") ?: return null,
        isOpen = data["isOpen"] as? Boolean ?: false,
        deliveryFeeCents = data.long("deliveryFee") ?: return null,
        ownerId = data.text("ownerId"),
        address = data.text("address"),
        phone = data.text("phone"),
        createdAtMillis = data.millis("createdAt"),
        promoFreeUntilMillis = data.millis("promoFreeUntil"),
    )
}

internal fun MenuItem.toFirestore(): FirestoreData = mapOf(
    "storeId" to storeId,
    "name" to name,
    "description" to description,
    "price" to priceCents,
    "promoPrice" to promoPriceCents,
    "category" to category.name,
    "section" to section,
    "orderCount" to orderCount,
    "isAvailable" to isAvailable,
    "photoUrl" to photoUrl,
    "videoUrl" to videoUrl,
    "options" to options.map {
        mapOf("id" to it.id, "name" to it.name, "price" to it.priceCents, "maxQuantity" to it.maxQuantity)
    },
)

internal fun menuItemFromFirestore(id: String, data: FirestoreData): MenuItem? {
    val category = data.enum<FoodCategory>("category") ?: return null
    return MenuItem(
        id = id,
        storeId = data.text("storeId").ifBlank { return null },
        name = data.text("name").ifBlank { return null },
        description = data.text("description"),
        priceCents = data.long("price") ?: return null,
        category = category,
        orderCount = data.int("orderCount") ?: 0,
        section = data.text("section").ifBlank { category.label },
        promoPriceCents = data.long("promoPrice"),
        options = data.list("options").mapNotNull { option ->
            MenuOption(
                id = option.text("id").ifBlank { return@mapNotNull null },
                name = option.text("name"),
                priceCents = option.long("price") ?: return@mapNotNull null,
                maxQuantity = option.int("maxQuantity") ?: 1,
            )
        },
        isAvailable = data["isAvailable"] as? Boolean ?: true,
        photoUrl = data["photoUrl"] as? String,
        videoUrl = data["videoUrl"] as? String,
    )
}

/** Só leitura: quem grava pedidos são as Cloud Functions; veja OrderDoc em functions/src/domain/documents.ts. */
internal fun orderFromFirestore(id: String, data: FirestoreData): Order? {
    return Order(
        id = id,
        customerId = data.text("customerId"),
        customerName = data.text("customerName"),
        storeId = data.text("storeId"),
        storeName = data.text("storeName"),
        items = data.list("items").map { item ->
            OrderItem(
                menuItemId = item.text("menuItemId"),
                name = item.text("name"),
                unitPriceCents = item.long("unitPrice") ?: return null,
                quantity = item.int("quantity") ?: return null,
                options = item.list("options").map { option ->
                    OrderItemOption(
                        name = option.text("name"),
                        unitPriceCents = option.long("unitPrice") ?: return null,
                        quantity = option.int("quantity") ?: return null,
                    )
                },
                note = item.text("note"),
            )
        },
        deliveryType = data.enum<DeliveryType>("deliveryType") ?: return null,
        deliveryAddress = data.text("deliveryAddress"),
        deliveryFeeCents = data.long("deliveryFee") ?: return null,
        commissionAmount = data.long("commissionAmount") ?: return null,
        paymentMethod = data.enum<PaymentMethod>("paymentMethod") ?: return null,
        status = data.enum<OrderStatus>("status") ?: return null,
        createdAtMillis = data.millis("createdAt") ?: return null,
        estimatedDeliveryAtMillis = data.millis("estimatedDeliveryAt") ?: return null,
    )
}

private fun FirestoreData.text(key: String): String = this[key] as? String ?: ""

private fun FirestoreData.long(key: String): Long? = (this[key] as? Number)?.toLong()

private fun FirestoreData.int(key: String): Int? = (this[key] as? Number)?.toInt()

private fun FirestoreData.millis(key: String): Long? = (this[key] as? Timestamp)?.toDate()?.time

@Suppress("UNCHECKED_CAST")
private fun FirestoreData.list(key: String): List<FirestoreData> =
    (this[key] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().map { it as FirestoreData }

private inline fun <reified T : Enum<T>> FirestoreData.enum(key: String): T? =
    enumValues<T>().find { it.name == this[key] }
