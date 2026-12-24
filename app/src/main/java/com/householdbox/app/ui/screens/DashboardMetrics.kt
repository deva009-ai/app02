package com.householdbox.app.ui.screens

import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryExpense
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

internal data class MonthSpend(
    val label: String,
    val groceryAmount: Double,
    val gasAmount: Double,
) {
    val total: Double
        get() = groceryAmount + gasAmount
}

internal enum class ExpensePeriod(val label: String, val description: String) {
    Daily("Day", "Today"),
    Weekly("Week", "Last 7 days"),
    Monthly("Month", "Month to date"),
}

internal data class ExpenseBucket(
    val label: String,
    val groceryAmount: Double,
    val gasAmount: Double,
) {
    val total: Double
        get() = groceryAmount + gasAmount
}

internal data class ExpensePeriodReport(
    val period: ExpensePeriod,
    val groceryAmount: Double,
    val gasAmount: Double,
    val buckets: List<ExpenseBucket>,
) {
    val total: Double
        get() = groceryAmount + gasAmount
}

internal fun expensePeriodReport(
    groceryExpenses: List<GroceryExpense>,
    gasRefills: List<GasRefill>,
    period: ExpensePeriod,
    nowMillis: Long = System.currentTimeMillis(),
): ExpensePeriodReport {
    val today = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val start = (today.clone() as Calendar).apply {
        when (period) {
            ExpensePeriod.Daily -> Unit
            ExpensePeriod.Weekly -> add(Calendar.DAY_OF_MONTH, -6)
            ExpensePeriod.Monthly -> set(Calendar.DAY_OF_MONTH, 1)
        }
    }
    val bucketCount = when (period) {
        ExpensePeriod.Daily -> 2
        ExpensePeriod.Weekly -> 7
        ExpensePeriod.Monthly -> ((today.get(Calendar.DAY_OF_MONTH) - 1) / 7) + 1
    }
    val buckets = when (period) {
        ExpensePeriod.Daily -> listOf(
            ExpenseBucket(
                label = "Groceries",
                groceryAmount = sumExpenses(groceryExpenses, start.timeInMillis, nowMillis),
                gasAmount = 0.0,
            ),
            ExpenseBucket(
                label = "Gas",
                groceryAmount = 0.0,
                gasAmount = sumGasCosts(gasRefills, start.timeInMillis, nowMillis),
            ),
        )
        ExpensePeriod.Weekly -> (0 until bucketCount).map { index ->
            val bucketStart = (start.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index)
            }
            val bucketEnd = (bucketStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 1)
            }
            expenseBucket(
                label = SimpleDateFormat("EEE", Locale.getDefault()).format(bucketStart.time),
                startMillis = bucketStart.timeInMillis,
                endExclusiveMillis = bucketEnd.timeInMillis,
                groceryExpenses = groceryExpenses,
                gasRefills = gasRefills,
                nowMillis = nowMillis,
            )
        }
        ExpensePeriod.Monthly -> (0 until bucketCount).map { index ->
            val bucketStart = (start.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, index * 7)
            }
            val bucketEnd = (bucketStart.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 7)
            }
            val monthEndExclusive = (start.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
            }
            val todayEndExclusive = (today.clone() as Calendar).apply {
                add(Calendar.DAY_OF_MONTH, 1)
            }
            val endDay = minOf(
                bucketStart.get(Calendar.DAY_OF_MONTH) + 6,
                today.get(Calendar.DAY_OF_MONTH),
                today.getActualMaximum(Calendar.DAY_OF_MONTH),
            )
            expenseBucket(
                label = "${bucketStart.get(Calendar.DAY_OF_MONTH)}-$endDay",
                startMillis = bucketStart.timeInMillis,
                endExclusiveMillis = minOf(
                    bucketEnd.timeInMillis,
                    monthEndExclusive.timeInMillis,
                    todayEndExclusive.timeInMillis,
                ),
                groceryExpenses = groceryExpenses,
                gasRefills = gasRefills,
                nowMillis = nowMillis,
            )
        }
    }
    return ExpensePeriodReport(
        period = period,
        groceryAmount = buckets.sumOf { it.groceryAmount },
        gasAmount = buckets.sumOf { it.gasAmount },
        buckets = buckets,
    )
}

private fun expenseBucket(
    label: String,
    startMillis: Long,
    endExclusiveMillis: Long,
    groceryExpenses: List<GroceryExpense>,
    gasRefills: List<GasRefill>,
    nowMillis: Long,
): ExpenseBucket =
    ExpenseBucket(
        label = label,
        groceryAmount = sumExpenses(
            groceryExpenses,
            startMillis,
            minOf(endExclusiveMillis - 1, nowMillis),
        ),
        gasAmount = sumGasCosts(
            gasRefills,
            startMillis,
            minOf(endExclusiveMillis - 1, nowMillis),
        ),
    )

private fun sumExpenses(expenses: List<GroceryExpense>, startMillis: Long, endMillis: Long): Double =
    expenses.asSequence()
        .filter { it.dateMillis >= startMillis && it.dateMillis <= endMillis }
        .sumOf { it.amount }

private fun sumGasCosts(refills: List<GasRefill>, startMillis: Long, endMillis: Long): Double =
    refills.asSequence()
        .filter { it.dateMillis >= startMillis && it.dateMillis <= endMillis }
        .sumOf { it.cost }

internal fun monthlySpending(
    groceryExpenses: List<GroceryExpense>,
    gasRefills: List<GasRefill>,
    nowMillis: Long = System.currentTimeMillis(),
): List<MonthSpend> {
    val currentMonth = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val monthLabelFormat = SimpleDateFormat("MMM", Locale.getDefault())

    return (5 downTo 0).map { monthsAgo ->
        val start = (currentMonth.clone() as Calendar).apply {
            add(Calendar.MONTH, -monthsAgo)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        val startMillis = start.timeInMillis
        val endMillis = end.timeInMillis
        MonthSpend(
            label = monthLabelFormat.format(start.time),
            groceryAmount = groceryExpenses
                .asSequence()
                .filter { it.dateMillis >= startMillis && it.dateMillis < endMillis }
                .sumOf { it.amount },
            gasAmount = gasRefills
                .asSequence()
                .filter { it.dateMillis >= startMillis && it.dateMillis < endMillis }
                .sumOf { it.cost },
        )
    }
}

internal fun estimateGasDaysRemaining(
    gasRefills: List<GasRefill>,
    gasLevelPercent: Int?,
): Int? {
    if (gasLevelPercent == null || gasRefills.size < 2) return null
    if (gasLevelPercent == 0) return 0

    val refillDates = gasRefills.map { it.dateMillis }.distinct().sorted()
    val intervals = refillDates.zipWithNext { earlier, later -> later - earlier }
        .filter { it > 0 }
    if (intervals.isEmpty()) return null

    val averageIntervalDays = intervals.average() / MILLIS_PER_DAY
    return (averageIntervalDays * gasLevelPercent / 100).roundToInt().coerceAtLeast(1)
}

internal data class GasUsageEstimate(
    val remainingKg: Double,
    val remainingPercent: Int,
    val daysRemaining: Int,
    val averageDailyUsageKg: Double,
    val usageRecordCount: Int,
    val expectedRefillDateMillis: Long,
)

internal fun estimateGasRemaining(
    gasRefills: List<GasRefill>,
    gasLevelPercent: Int?,
    gasLevelUpdatedAtMillis: Long?,
    nowMillis: Long = System.currentTimeMillis(),
): GasUsageEstimate? {
    val latestRefill = gasRefills.maxByOrNull { it.dateMillis } ?: return null
    val capacityKg = latestRefill.cylinderKg
    if (!capacityKg.isFinite() || capacityKg <= 0.0) return null
    val dailyUsageRates = recordedGasDailyUsageRates(gasRefills)
    if (dailyUsageRates.isEmpty()) return null
    val averageDailyUsageKg = dailyUsageRates.average()
    if (!averageDailyUsageKg.isFinite() || averageDailyUsageKg <= 0.0) return null

    val baselineDateMillis = maxOf(
        gasLevelUpdatedAtMillis
            ?: if (gasLevelPercent == null) latestRefill.dateMillis else nowMillis,
        latestRefill.dateMillis,
    )
    val elapsedDays = (nowMillis - baselineDateMillis)
        .coerceAtLeast(0)
        .toDouble() / MILLIS_PER_DAY
    val startingKg = capacityKg * (gasLevelPercent ?: 100) / 100.0
    val remainingKg =
        (startingKg - averageDailyUsageKg * elapsedDays).coerceIn(0.0, capacityKg)
    val daysRemaining = if (remainingKg == 0.0) {
        0
    } else {
        ceil(remainingKg / averageDailyUsageKg).toInt().coerceAtLeast(1)
    }
    val todayMillis = Math.floorDiv(nowMillis, DAY_MILLIS) * DAY_MILLIS
    return GasUsageEstimate(
        remainingKg = remainingKg,
        remainingPercent = (remainingKg / capacityKg * 100).roundToInt(),
        daysRemaining = daysRemaining,
        averageDailyUsageKg = averageDailyUsageKg,
        usageRecordCount = dailyUsageRates.size,
        expectedRefillDateMillis = todayMillis + daysRemaining * DAY_MILLIS,
    )
}

private fun recordedGasDailyUsageRates(refills: List<GasRefill>): List<Double> {
    val orderedRefills = refills.sortedBy { it.dateMillis }
    return orderedRefills.mapIndexedNotNull { index, refill ->
        val recordedUsage = refill.estimatedDailyUsageKg
        if (
            recordedUsage != null &&
            recordedUsage.isFinite() &&
            recordedUsage > 0.0 &&
            refill.cylinderKg.isFinite() &&
            refill.cylinderKg > 0.0 &&
            recordedUsage <= refill.cylinderKg
        ) {
            return@mapIndexedNotNull recordedUsage
        }

        val nextRefill = orderedRefills.getOrNull(index + 1) ?: return@mapIndexedNotNull null
        val elapsedMillis = nextRefill.dateMillis - refill.dateMillis
        if (elapsedMillis <= 0 || !refill.cylinderKg.isFinite() || refill.cylinderKg <= 0.0) {
            return@mapIndexedNotNull null
        }
        (refill.cylinderKg / (elapsedMillis / MILLIS_PER_DAY))
            .takeIf { it.isFinite() && it > 0.0 }
    }
}

private const val MILLIS_PER_DAY = 86_400_000.0
private const val DAY_MILLIS = 86_400_000L
