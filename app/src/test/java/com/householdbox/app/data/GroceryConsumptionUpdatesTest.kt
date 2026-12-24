package com.householdbox.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroceryConsumptionUpdatesTest {
    @Test
    fun updatesProductDayWithoutRemovingOtherDays() {
        val yesterday = GroceryConsumption("old", "rice", "Rice", "kg", 1L, 2.0)
        val todayRice = GroceryConsumption("rice-before", "rice", "Rice", "kg", 2L, 1.0)
        val todayOil = GroceryConsumption("oil", "oil", "Oil", "L", 2L, 0.5)
        val replacement = GroceryConsumption("rice-after", "rice", "Rice", "kg", 2L, 3.0)

        val result = upsertGroceryConsumptions(
            existing = listOf(yesterday, todayRice, todayOil),
            updates = listOf(replacement),
        )

        assertEquals(3, result.size)
        assertEquals(
            3.0,
            result.single { it.productId == "rice" && it.dateMillis == 2L }.amount,
            0.0,
        )
        assertTrue(result.contains(todayOil))
        assertTrue(result.contains(yesterday))
    }

    @Test
    fun emptyUpdateLeavesHistoryUnchanged() {
        val existing = listOf(GroceryConsumption("id", "rice", "Rice", "kg", 1L, 1.0))

        assertEquals(existing, upsertGroceryConsumptions(existing, emptyList()))
    }
}
