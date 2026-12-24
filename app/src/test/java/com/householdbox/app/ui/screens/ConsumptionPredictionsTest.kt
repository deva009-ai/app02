package com.householdbox.app.ui.screens

import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConsumptionPredictionsTest {
    @Test
    fun predictsRunOutAndPurchaseDatesFromDailyLogs() {
        val dayMillis = 86_400_000L
        val product = GroceryItem(
            id = "rice",
            name = "Rice",
            quantity = "1",
            stockQuantity = 8,
            lowStockThreshold = 2,
            unit = "kg",
        )
        val history = listOf(
            consumption("1", dayMillis, 1.0),
            consumption("2", dayMillis * 2, 2.0),
            consumption("3", dayMillis * 3, 1.0),
        )

        val prediction = consumptionPredictions(
            products = listOf(product),
            history = history,
            nowMillis = dayMillis * 3,
        ).single()

        assertEquals(4.0 / 3.0, prediction.averageDailyUse!!, 0.0001)
        assertEquals(28.0 / 3.0, prediction.weeklyUse!!, 0.0001)
        assertEquals(5, prediction.daysUntilLowStock)
        assertEquals(6, prediction.daysUntilRunOut)
        assertEquals(dayMillis * 8, prediction.recommendedPurchaseDateMillis)
        assertEquals(dayMillis * 9, prediction.estimatedRunOutDateMillis)
        assertEquals(3, prediction.loggedDays)
    }

    @Test
    fun recommendsBuyingTodayWhenStockIsAlreadyEmpty() {
        val dayMillis = 86_400_000L
        val product = GroceryItem(
            id = "rice",
            name = "Rice",
            quantity = "1",
            stockQuantity = 0,
            lowStockThreshold = 2,
            unit = "kg",
        )
        val history = listOf(
            consumption("1", dayMillis, 1.0),
            consumption("2", dayMillis * 2, 1.0),
            consumption("3", dayMillis * 3, 1.0),
        )

        val prediction = consumptionPredictions(
            listOf(product),
            history,
            nowMillis = dayMillis * 3 + 12_000,
        ).single()

        assertEquals(0, prediction.daysUntilRunOut)
        assertEquals(dayMillis * 3, prediction.estimatedRunOutDateMillis)
        assertEquals(dayMillis * 3, prediction.recommendedPurchaseDateMillis)
    }

    @Test
    fun showsProductButWithholdsForecastUntilThreeDaysAreLogged() {
        val dayMillis = 86_400_000L
        val product = GroceryItem("rice", "Rice", "1")
        val history = listOf(
            consumption("1", dayMillis, 1.0),
            consumption("2", dayMillis * 2, 2.0),
        )

        val prediction =
            consumptionPredictions(listOf(product), history, dayMillis * 2).single()

        assertNull(prediction.averageDailyUse)
        assertNull(prediction.daysUntilRunOut)
        assertNull(prediction.recommendedPurchaseDateMillis)
        assertEquals(2, prediction.loggedDays)
    }

    @Test
    fun aggregatesConsumptionRecordsByProductAndDay() {
        val dayMillis = 86_400_000L
        val product = GroceryItem("rice", "Rice", "1", stockQuantity = 10, unit = "kg")
        val history = listOf(
            consumption("1", dayMillis, 1.0),
            consumption("2", dayMillis, 2.0),
            consumption("3", dayMillis * 2, 1.0),
            consumption("4", dayMillis * 3, 2.0),
        )

        val prediction =
            consumptionPredictions(listOf(product), history, nowMillis = dayMillis * 3).single()

        assertEquals(3, prediction.loggedDays)
        assertEquals(2.0, prediction.averageDailyUse!!, 0.0001)
        assertEquals(5, prediction.daysUntilRunOut)
    }

    @Test
    fun ignoresInvalidConsumptionValuesWhenForecasting() {
        val dayMillis = 86_400_000L
        val product = GroceryItem("rice", "Rice", "1", stockQuantity = 8, unit = "kg")
        val history = listOf(
            consumption("1", dayMillis, 1.0),
            consumption("2", dayMillis * 2, 1.0),
            consumption("3", dayMillis * 3, 1.0),
            consumption("invalid", dayMillis * 3, Double.NaN),
            consumption("negative", dayMillis * 3, -100.0),
        )

        val prediction =
            consumptionPredictions(listOf(product), history, nowMillis = dayMillis * 3).single()

        assertEquals(3, prediction.loggedDays)
        assertEquals(1.0, prediction.averageDailyUse!!, 0.0001)
        assertEquals(8, prediction.daysUntilRunOut)
    }

    @Test
    fun withholdsDatesWhenCurrentStockIsNotTracked() {
        val dayMillis = 86_400_000L
        val product = GroceryItem("rice", "Rice", "1")
        val history = listOf(
            consumption("1", dayMillis, 1.0),
            consumption("2", dayMillis * 2, 1.0),
            consumption("3", dayMillis * 3, 1.0),
        )

        val prediction =
            consumptionPredictions(listOf(product), history, dayMillis * 3).single()

        assertEquals(7.0, prediction.weeklyUse!!, 0.0001)
        assertNull(prediction.daysUntilRunOut)
        assertNull(prediction.recommendedPurchaseDateMillis)
        assertNull(prediction.estimatedRunOutDateMillis)
    }

    private fun consumption(id: String, date: Long, amount: Double) =
        GroceryConsumption(id, "rice", "Rice", "kg", date, amount)
}
