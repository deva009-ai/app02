package com.householdbox.app.ui.screens

import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryItem
import kotlin.math.ceil

internal data class ConsumptionPrediction(
    val productId: String,
    val productName: String,
    val unit: String,
    val currentStock: Int?,
    val averageDailyUse: Double?,
    val weeklyUse: Double?,
    val daysUntilLowStock: Int?,
    val daysUntilRunOut: Int?,
    val recommendedPurchaseDateMillis: Long?,
    val estimatedRunOutDateMillis: Long?,
    val loggedDays: Int,
)

internal fun consumptionPredictions(
    products: List<GroceryItem>,
    history: List<GroceryConsumption>,
    nowMillis: Long = System.currentTimeMillis(),
    shoppingFrequency: ShoppingFrequency? = null,
): List<ConsumptionPrediction> {
    val windowStart = nowMillis - USAGE_WINDOW_MILLIS
    val todayMillis = Math.floorDiv(nowMillis, DAY_MILLIS) * DAY_MILLIS
    val dailyTotalsByProduct = mutableMapOf<String, MutableMap<Long, Double>>()
    history.forEach { record ->
        if (
            record.dateMillis !in windowStart..nowMillis ||
            !record.amount.isFinite() ||
            record.amount < 0.0
        ) {
            return@forEach
        }
        val dailyTotals = dailyTotalsByProduct.getOrPut(record.productId) { mutableMapOf() }
        val dailyTotal = (dailyTotals[record.dateMillis] ?: 0.0) + record.amount
        if (dailyTotal.isFinite()) dailyTotals[record.dateMillis] = dailyTotal
    }

    return products.map { product ->
        val dailyTotals = dailyTotalsByProduct[product.id]?.values.orEmpty()
        val averageDailyUse = dailyTotals
            .takeIf { it.size >= MIN_LOGGED_DAYS }
            ?.average()
            ?.takeIf { it.isFinite() && it > 0.0 }
        val daysUntilLowStock = when {
            product.stockQuantity == null -> null
            product.stockQuantity <= product.lowStockThreshold -> 0
            averageDailyUse == null || averageDailyUse <= 0.0 -> null
            else -> ceil(
                (product.stockQuantity - product.lowStockThreshold) / averageDailyUse,
            ).toInt().coerceAtLeast(1)
        }
        val daysUntilRunOut = when {
            product.stockQuantity == null -> null
            product.stockQuantity <= 0 -> 0
            averageDailyUse == null || averageDailyUse <= 0.0 -> null
            else -> ceil(product.stockQuantity / averageDailyUse).toInt().coerceAtLeast(1)
        }
        val lowStockDateMillis =
            daysUntilLowStock?.let { todayMillis + it * DAY_MILLIS }
        ConsumptionPrediction(
            productId = product.id,
            productName = product.name,
            unit = product.unit,
            currentStock = product.stockQuantity,
            averageDailyUse = averageDailyUse,
            weeklyUse = averageDailyUse?.times(7)?.takeIf { it.isFinite() },
            daysUntilLowStock = daysUntilLowStock,
            daysUntilRunOut = daysUntilRunOut,
            recommendedPurchaseDateMillis = recommendedShoppingDate(
                lowStockDateMillis = lowStockDateMillis,
                shoppingFrequency = shoppingFrequency,
                todayMillis = todayMillis,
            ),
            estimatedRunOutDateMillis =
                daysUntilRunOut?.let { todayMillis + it * DAY_MILLIS },
            loggedDays = dailyTotals.size,
        )
    }.sortedWith(
        compareBy<ConsumptionPrediction> { it.recommendedPurchaseDateMillis == null }
            .thenBy { it.recommendedPurchaseDateMillis ?: Long.MAX_VALUE },
    )
}

private fun recommendedShoppingDate(
    lowStockDateMillis: Long?,
    shoppingFrequency: ShoppingFrequency?,
    todayMillis: Long,
): Long? {
    if (lowStockDateMillis == null || lowStockDateMillis <= todayMillis) {
        return lowStockDateMillis
    }
    if (shoppingFrequency == null) return lowStockDateMillis

    val nextShoppingDate = shoppingFrequency.nextShoppingDateMillis
    val followingShoppingDate =
        nextShoppingDate + shoppingFrequency.intervalDays * DAY_MILLIS
    return if (
        nextShoppingDate < lowStockDateMillis &&
        lowStockDateMillis <= followingShoppingDate
    ) {
        nextShoppingDate
    } else {
        lowStockDateMillis
    }
}

private const val MIN_LOGGED_DAYS = 3
private const val DAY_MILLIS = 24L * 60 * 60 * 1000
private const val USAGE_WINDOW_MILLIS = 30L * 24 * 60 * 60 * 1000
