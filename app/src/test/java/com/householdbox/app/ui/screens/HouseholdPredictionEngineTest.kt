package com.householdbox.app.ui.screens

import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HouseholdPredictionEngineTest {
    @Test
    fun analyzesPurchaseFrequencyAndProjectsNextShoppingDate() {
        val dayMillis = 86_400_000L
        val now = dayMillis * 20 + 12 * 60 * 60 * 1000
        val expenses = listOf(
            GroceryExpense("first", dayMillis * 5, 50.0, ""),
            GroceryExpense("second", dayMillis * 12, 60.0, ""),
            GroceryExpense("same-day", dayMillis * 12 + 8_000, 10.0, ""),
            GroceryExpense("future", dayMillis * 21, 20.0, ""),
        )

        val frequency = analyzeShoppingFrequency(expenses, now)

        assertEquals(7, frequency?.intervalDays)
        assertEquals(2, frequency?.purchaseDaysAnalyzed)
        assertEquals(dayMillis * 26, frequency?.nextShoppingDateMillis)
    }

    @Test
    fun usesConsumptionAndPurchaseRhythmForGroceryPurchaseDate() {
        val dayMillis = 86_400_000L
        val now = dayMillis * 20 + 12 * 60 * 60 * 1000
        val product = GroceryItem(
            id = "rice",
            name = "Rice",
            quantity = "1",
            stockQuantity = 7,
            lowStockThreshold = 1,
            unit = "kg",
        )
        val consumptions = listOf(
            consumption("1", dayMillis * 17, 1.0),
            consumption("2", dayMillis * 18, 1.0),
            consumption("3", dayMillis * 19, 1.0),
        )
        val expenses = listOf(
            GroceryExpense("first", dayMillis * 11, 50.0, ""),
            GroceryExpense("second", dayMillis * 18, 60.0, ""),
        )

        val prediction = predictHouseholdNeeds(
            groceries = listOf(product),
            consumptions = consumptions,
            groceryExpenses = expenses,
            gasRefills = emptyList(),
            gasLevelPercent = null,
            gasLevelUpdatedAtMillis = null,
            nowMillis = now,
        )

        assertEquals(7, prediction.shoppingFrequency?.intervalDays)
        assertEquals(dayMillis * 25, prediction.groceryPredictions.single().recommendedPurchaseDateMillis)
        assertEquals(7.0, prediction.groceryPredictions.single().weeklyUse!!, 0.0001)
        assertNull(prediction.gasUsageEstimate)
    }

    @Test
    fun handlesMissingHistoryWithoutInventingForecasts() {
        val product = GroceryItem("rice", "Rice", "1")

        val prediction = predictHouseholdNeeds(
            groceries = listOf(product),
            consumptions = emptyList(),
            groceryExpenses = emptyList(),
            gasRefills = emptyList(),
            gasLevelPercent = null,
            gasLevelUpdatedAtMillis = null,
            nowMillis = 100_000L,
        )

        assertNull(prediction.shoppingFrequency)
        assertNull(prediction.gasUsageEstimate)
        assertNull(prediction.groceryPredictions.single().averageDailyUse)
        assertNull(prediction.groceryPredictions.single().recommendedPurchaseDateMillis)
    }

    @Test
    fun combinesGasUsageEstimateWithGroceryForecasts() {
        val dayMillis = 86_400_000L
        val now = dayMillis * 20 + 12 * 60 * 60 * 1000
        val gasPurchase = dayMillis * 18 + 12 * 60 * 60 * 1000
        val prediction = predictHouseholdNeeds(
            groceries = emptyList(),
            consumptions = emptyList(),
            groceryExpenses = emptyList(),
            gasRefills = listOf(
                GasRefill(
                    id = "gas",
                    dateMillis = gasPurchase,
                    cylinderKg = 14.0,
                    cost = 900.0,
                    estimatedDailyUsageKg = 0.5,
                ),
            ),
            gasLevelPercent = 100,
            gasLevelUpdatedAtMillis = gasPurchase,
            nowMillis = now,
        )

        assertEquals(13.0, prediction.gasUsageEstimate?.remainingKg ?: 0.0, 0.0001)
        assertEquals(26, prediction.gasUsageEstimate?.daysRemaining)
    }

    private fun consumption(id: String, date: Long, amount: Double) =
        GroceryConsumption(id, "rice", "Rice", "kg", date, amount)
}
