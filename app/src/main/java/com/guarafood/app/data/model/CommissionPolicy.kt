package com.guarafood.app.data.model

/**
 * Comissão do GuaraFood sobre o subtotal dos itens: 10%, com mínimo de R$ 1,00 e sem teto, e grátis nos 30
 * primeiros dias da loja. Aqui serve para exibir; quem decide o valor cobrado é functions/src/domain/commission.ts.
 */
object CommissionPolicy {
    const val PERCENT = 10L
    const val MIN_CENTS = 100L
    const val FREE_TRIAL_DAYS = 30

    fun commissionCents(subtotalCents: Long, isFree: Boolean = false): Long {
        if (isFree) return 0
        val rounded = (subtotalCents * PERCENT + 50) / 100
        return rounded.coerceAtLeast(MIN_CENTS)
    }
}
