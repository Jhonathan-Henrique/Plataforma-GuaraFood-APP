package com.guarafood.app.ui.components

import com.guarafood.app.data.model.Store
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")

fun formatBrl(cents: Long): String = String.format(PtBr, "R$ %,.2f", cents / 100.0)

/** Valor para preencher campos de preço, sem o símbolo da moeda. */
fun formatPriceInput(cents: Long): String = String.format(PtBr, "%.2f", cents / 100.0)

private val PriceInput = Regex("""(\d{1,3}(?:\.\d{3})+|\d{1,6})(?:[,.](\d{1,2}))?""")

/** Lê preços digitados, como "19,90", "19.9", "R$ 1.200" ou "12". Devolve centavos, ou nulo se não for um preço. */
fun parsePriceCents(text: String): Long? {
    val match = PriceInput.matchEntire(text.replace("R$", "").trim()) ?: return null
    val (reais, cents) = match.destructured
    return reais.replace(".", "").toLong() * 100 + cents.padEnd(2, '0').toLong()
}

fun formatRating(rating: Double): String = String.format(PtBr, "%.1f", rating)

fun formatDeliveryTime(store: Store): String = "${store.deliveryMinMinutes}-${store.deliveryMaxMinutes} min"

fun formatElapsed(sinceMillis: Long, nowMillis: Long): String {
    val minutes = (nowMillis - sinceMillis) / 60_000
    return when {
        minutes < 1 -> "Agora"
        minutes < 60 -> "Há $minutes min"
        minutes < 24 * 60 -> "Há ${minutes / 60} h"
        else -> SimpleDateFormat("dd/MM", PtBr).format(Date(sinceMillis))
    }
}

fun formatDate(millis: Long): String = SimpleDateFormat("dd/MM/yyyy", PtBr).format(Date(millis))

fun formatTime(millis: Long): String = SimpleDateFormat("HH:mm", PtBr).format(Date(millis))

fun formatDateTime(millis: Long): String = SimpleDateFormat("dd/MM 'às' HH:mm", PtBr).format(Date(millis))
