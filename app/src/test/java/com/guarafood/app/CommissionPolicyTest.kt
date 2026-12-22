package com.guarafood.app

import com.guarafood.app.data.model.CommissionPolicy.commissionCents
import com.guarafood.app.data.model.FoodCategory
import com.guarafood.app.data.model.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommissionPolicyTest {
    @Test
    fun appliesMinimumOnSmallOrders() = assertEquals(100L, commissionCents(900))

    @Test
    fun appliesTenPercent() = assertEquals(400L, commissionCents(4000))

    @Test
    fun roundsToNearestCent() {
        assertEquals(199L, commissionCents(1994))
        assertEquals(200L, commissionCents(1995))
    }

    @Test
    fun freePeriodCostsNothing() = assertEquals(0L, commissionCents(12000, isFree = true))

    @Test
    fun storeIsFreeForItsFirst30DaysOrUntilThePromotionEnds() {
        val day = 24L * 60 * 60 * 1000
        val store = Store("s", "Loja", "Centro", FoodCategory.LANCHES, 0.0, 0, 20, 40, isOpen = true)
        assertNull(store.commissionFreeUntilMillis)
        assertFalse(store.isCommissionFree(0))

        val new = store.copy(createdAtMillis = 1_000)
        assertTrue(new.isCommissionFree(1_000 + 30 * day - 1))
        assertFalse(new.isCommissionFree(1_000 + 30 * day))
        assertEquals(60 * day, new.copy(promoFreeUntilMillis = 60 * day).commissionFreeUntilMillis)
        assertEquals(1_000 + 30 * day, new.copy(promoFreeUntilMillis = 5 * day).commissionFreeUntilMillis)
    }

    @Test
    fun largeOrdersHaveNoCap() = assertEquals(1200L, commissionCents(12000))
}
