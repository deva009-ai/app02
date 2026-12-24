package com.householdbox.app.ui.screens

import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import kotlin.math.roundToInt

internal data class ShoppingFrequency(
    val intervalDays: Int,
    val nextShoppingDateMillis: Long,
    val purchaseDaysAnalyzed: Int,
)

internal data class HouseholdPredictionReport(
    val shoppingFrequency: ShoppingFrequency?,
    val groceryPredictions: List<ConsumptionPrediction>,
    val gasUsageEstimate: GasUsageEstimate?,
)

internal fun predictHouseholdNeeds(
    groceries: List<GroceryItem>,
    consumptions: List<GroceryConsumption>,
    groceryExpenses: List<GroceryExpense>,
    gasRefills: List<GasRefill>,
    gasLevelPercent: Int?,
    gasLevelUpdatedAtMillis: Long?,
    nowMillis: Long = System.currentTimeMillis(),
): HouseholdPredictionReport {
    val shoppingFrequency = analyzeShoppingFrequency(groceryExpenses, nowMillis)
    return HouseholdPredictionReport(
        shoppingFrequency = shoppingFrequency,
        groceryPredictions = consumptionPredictions(
            products = groceries,
            history = consumptions,
            nowMillis = nowMillis,
            shoppingFrequency = shoppingFrequency,
        ),
        gasUsageEstimate = estimateGasRemaining(
            gasRefills = gasRefills,
            gasLevelPercent = gasLevelPercent,
            gasLevelUpdatedAtMillis = gasLevelUpdatedAtMillis,
            nowMillis = nowMillis,
        ),
    )
}

internal fun analyzeShoppingFrequency(
    groceryExpenses: List<GroceryExpense>,
    nowMillis: Long,
): ShoppingFrequency? {
    val todayMillis = Math.floorDiv(nowMillis, DAY_MILLIS) * DAY_MILLIS
    val purchaseDays = groceryExpenses.asSequence()
        .filter { it.dateMillis <= nowMillis }
        .map { Math.floorDiv(it.dateMillis, DAY_MILLIS) * DAY_MILLIS }
        .distinct()
        .sorted()
        .toList()
    if (purchaseDays.size < 2) return null

    val intervals = purchaseDays.zipWithNext { previous, next ->
        ((next - previous).toDouble() / MILLIS_PER_DAY).roundToInt().coerceAtLeast(1)
    }
    val intervalDays = intervals.average().roundToInt().coerceAtLeast(1)
    val intervalMillis = intervalDays * DAY_MILLIS
    var nextShoppingDate = purchaseDays.last() + intervalMillis
    while (nextShoppingDate < todayMillis) nextShoppingDate += intervalMillis
    return ShoppingFrequency(
        intervalDays = intervalDays,
        nextShoppingDateMillis = nextShoppingDate,
        purchaseDaysAnalyzed = purchaseDays.size,
    )
}

private const val DAY_MILLIS = 86_400_000L
private const val MILLIS_PER_DAY = 86_400_000.0
