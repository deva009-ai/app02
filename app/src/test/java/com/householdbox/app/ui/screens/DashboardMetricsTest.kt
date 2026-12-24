package com.householdbox.app.ui.screens

import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryExpense
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DashboardMetricsTest {
    @Test
    fun monthlySpendingCombinesGroceryAndGasCostsForTheCurrentMonth() {
        val expenses = listOf(
            GroceryExpense("this-month", millis(2025, Calendar.MARCH, 3), 75.0, ""),
            GroceryExpense("last-month", millis(2025, Calendar.FEBRUARY, 28), 45.0, ""),
        )
        val refills = listOf(
            GasRefill("this-month", millis(2025, Calendar.MARCH, 8), 14.2, 900.0),
            GasRefill("last-month", millis(2025, Calendar.FEBRUARY, 10), 14.2, 850.0),
        )

        val currentMonth = monthlySpending(
            groceryExpenses = expenses,
            gasRefills = refills,
            nowMillis = millis(2025, Calendar.MARCH, 15),
        ).last()

        assertEquals(75.0, currentMonth.groceryAmount, 0.0)
        assertEquals(900.0, currentMonth.gasAmount, 0.0)
        assertEquals(975.0, currentMonth.total, 0.0)
    }

    @Test
    fun dailyExpenseReportIncludesOnlyTodayAndSplitsGroceryAndGas() {
        val now = millis(2025, Calendar.MARCH, 15)
        val expenses = listOf(
            GroceryExpense("today", now, 20.0, ""),
            GroceryExpense("yesterday", millis(2025, Calendar.MARCH, 14), 30.0, ""),
        )
        val refills = listOf(
            GasRefill("today", now, 14.2, 40.0),
            GasRefill("tomorrow", millis(2025, Calendar.MARCH, 16), 14.2, 50.0),
        )

        val report = expensePeriodReport(
            groceryExpenses = expenses,
            gasRefills = refills,
            period = ExpensePeriod.Daily,
            nowMillis = now,
        )

        assertEquals(20.0, report.groceryAmount, 0.0)
        assertEquals(40.0, report.gasAmount, 0.0)
        assertEquals(60.0, report.total, 0.0)
        assertEquals(2, report.buckets.size)
    }

    @Test
    fun weeklyExpenseReportCoversSevenDaysWithoutCountingBoundaryTwice() {
        val now = millis(2025, Calendar.MARCH, 15)
        val expenses = listOf(
            GroceryExpense("week-start", millis(2025, Calendar.MARCH, 9), 10.0, ""),
            GroceryExpense("today", now, 20.0, ""),
            GroceryExpense("outside", millis(2025, Calendar.MARCH, 8), 90.0, ""),
        )
        val refills = listOf(
            GasRefill("week-start", midnight(2025, Calendar.MARCH, 9), 14.2, 5.0),
            GasRefill("day-boundary", midnight(2025, Calendar.MARCH, 10), 14.2, 7.0),
            GasRefill("today", now, 14.2, 40.0),
        )

        val report = expensePeriodReport(
            groceryExpenses = expenses,
            gasRefills = refills,
            period = ExpensePeriod.Weekly,
            nowMillis = now,
        )

        assertEquals(30.0, report.groceryAmount, 0.0)
        assertEquals(52.0, report.gasAmount, 0.0)
        assertEquals(7, report.buckets.size)
        assertEquals(report.total, report.buckets.sumOf { it.total }, 0.0)
    }

    @Test
    fun monthlyReportGroupsCurrentMonthIntoWeeklyBuckets() {
        val now = millis(2025, Calendar.MARCH, 15)
        val expenses = listOf(
            GroceryExpense("first-week", millis(2025, Calendar.MARCH, 3), 25.0, ""),
            GroceryExpense("week-boundary", midnight(2025, Calendar.MARCH, 8), 3.0, ""),
            GroceryExpense("second-week", millis(2025, Calendar.MARCH, 10), 30.0, ""),
            GroceryExpense("outside-month", millis(2025, Calendar.FEBRUARY, 28), 99.0, ""),
        )
        val refills = listOf(
            GasRefill("third-week", millis(2025, Calendar.MARCH, 15), 14.2, 40.0),
        )

        val report = expensePeriodReport(
            groceryExpenses = expenses,
            gasRefills = refills,
            period = ExpensePeriod.Monthly,
            nowMillis = now,
        )

        assertEquals(58.0, report.groceryAmount, 0.0)
        assertEquals(40.0, report.gasAmount, 0.0)
        assertEquals(listOf("1-7", "8-14", "15-15"), report.buckets.map { it.label })
    }

    @Test
    fun gasPredictionUsesRecordedRefillIntervalAndCurrentLevel() {
        val refills = listOf(
            GasRefill("first", millis(2025, Calendar.JANUARY, 1), 14.2, 900.0),
            GasRefill("second", millis(2025, Calendar.JANUARY, 31), 14.2, 900.0),
        )

        assertEquals(15, estimateGasDaysRemaining(refills, 50))
        assertEquals(0, estimateGasDaysRemaining(refills, 0))
        assertNull(estimateGasDaysRemaining(refills.take(1), 50))
        assertNull(estimateGasDaysRemaining(refills, null))
    }

    @Test
    fun gasRemainingEstimateSubtractsDailyUsageSinceTheLatestReading() {
        val purchaseDate = millis(2025, Calendar.JANUARY, 1)
        val refill = GasRefill(
            id = "current",
            dateMillis = purchaseDate,
            cylinderKg = 14.2,
            cost = 900.0,
            estimatedDailyUsageKg = 0.5,
        )

        val estimate = estimateGasRemaining(
            gasRefills = listOf(refill),
            gasLevelPercent = 100,
            gasLevelUpdatedAtMillis = purchaseDate,
            nowMillis = purchaseDate + 4 * 86_400_000L,
        )

        requireNotNull(estimate)
        assertEquals(12.2, estimate.remainingKg, 0.0001)
        assertEquals(86, estimate.remainingPercent)
        assertEquals(25, estimate.daysRemaining)
        assertEquals(
            Math.floorDiv(purchaseDate + 4 * 86_400_000L, 86_400_000L) * 86_400_000L +
                25 * 86_400_000L,
            estimate.expectedRefillDateMillis,
        )
    }

    @Test
    fun gasRemainingEstimateUsesManualReadingAsItsConsumptionBaseline() {
        val now = millis(2025, Calendar.JANUARY, 10)
        val refill = GasRefill(
            id = "current",
            dateMillis = millis(2025, Calendar.JANUARY, 1),
            cylinderKg = 14.0,
            cost = 900.0,
            estimatedDailyUsageKg = 0.5,
        )

        val estimate = estimateGasRemaining(
            gasRefills = listOf(refill),
            gasLevelPercent = 50,
            gasLevelUpdatedAtMillis = now - 86_400_000L,
            nowMillis = now,
        )

        requireNotNull(estimate)
        assertEquals(6.5, estimate.remainingKg, 0.0001)
        assertEquals(13, estimate.daysRemaining)
    }

    @Test
    fun gasPredictionAveragesCurrentAndPreviousCylinderUsage() {
        val firstPurchase = millis(2025, Calendar.JANUARY, 1)
        val currentPurchase = firstPurchase + 10 * 86_400_000L
        val refills = listOf(
            GasRefill("previous", firstPurchase, 10.0, 900.0),
            GasRefill(
                "current",
                currentPurchase,
                14.0,
                900.0,
                estimatedDailyUsageKg = 0.5,
            ),
        )

        val estimate = estimateGasRemaining(
            gasRefills = refills,
            gasLevelPercent = 100,
            gasLevelUpdatedAtMillis = currentPurchase,
            nowMillis = currentPurchase,
        )

        requireNotNull(estimate)
        assertEquals(0.75, estimate.averageDailyUsageKg, 0.0001)
        assertEquals(2, estimate.usageRecordCount)
        assertEquals(19, estimate.daysRemaining)
    }

    private fun millis(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 12, 0, 0)
        }.timeInMillis

    private fun midnight(year: Int, month: Int, day: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(year, month, day, 0, 0, 0)
        }.timeInMillis
}
