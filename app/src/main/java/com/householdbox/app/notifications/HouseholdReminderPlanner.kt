package com.householdbox.app.notifications

import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryExpense
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.data.NotificationPreferences
import com.householdbox.app.ui.screens.predictHouseholdNeeds
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal enum class ReminderCategory(val notificationId: Int) {
    LowStock(1),
    UpcomingPurchase(2),
    Expiry(3),
    GasRefill(4),
}

internal data class HouseholdReminder(
    val category: ReminderCategory,
    val title: String,
    val message: String,
)

internal fun planHouseholdReminders(
    groceries: List<GroceryItem>,
    consumptions: List<GroceryConsumption>,
    groceryExpenses: List<GroceryExpense>,
    gasRefills: List<GasRefill>,
    gasLevelPercent: Int?,
    gasLevelUpdatedAtMillis: Long?,
    preferences: NotificationPreferences,
    nowMillis: Long,
): List<HouseholdReminder> {
    val todayMillis = Math.floorDiv(nowMillis, DAY_MILLIS) * DAY_MILLIS
    val prediction = predictHouseholdNeeds(
        groceries = groceries,
        consumptions = consumptions,
        groceryExpenses = groceryExpenses,
        gasRefills = gasRefills,
        gasLevelPercent = gasLevelPercent,
        gasLevelUpdatedAtMillis = gasLevelUpdatedAtMillis,
        nowMillis = nowMillis,
    )
    val reminders = mutableListOf<HouseholdReminder>()

    if (preferences.lowStockEnabled) {
        val lowStockItems = groceries.filter { item ->
            item.stockQuantity?.let { it <= item.lowStockThreshold } == true
        }
        if (lowStockItems.isNotEmpty()) {
            reminders += HouseholdReminder(
                category = ReminderCategory.LowStock,
                title = "Low grocery stock",
                message = itemNames(lowStockItems.map { it.name }),
            )
        }
    }

    if (preferences.upcomingPurchaseEnabled) {
        val purchaseCutoff =
            todayMillis + preferences.purchaseLeadDays * DAY_MILLIS
        val upcomingItems = prediction.groceryPredictions.filter { item ->
            val date = item.recommendedPurchaseDateMillis
            item.daysUntilLowStock != null &&
                item.daysUntilLowStock > 0 &&
                date != null &&
                date in todayMillis..purchaseCutoff
        }
        if (upcomingItems.isNotEmpty()) {
            val earliestDate = upcomingItems
                .mapNotNull { it.recommendedPurchaseDateMillis }
                .minOrNull()
            if (earliestDate != null) {
                reminders += HouseholdReminder(
                    category = ReminderCategory.UpcomingPurchase,
                    title = "Upcoming grocery purchase",
                    message = "${itemNames(upcomingItems.map { it.productName })}. " +
                        "Recommended by ${formatDate(earliestDate)}.",
                )
            }
        }
    }

    if (preferences.expiryEnabled) {
        val expiryCutoff = todayMillis + preferences.expiryLeadDays * DAY_MILLIS
        val expiringItems = groceries.filter { item ->
            item.expiryDateMillis?.let { it in todayMillis..expiryCutoff } == true
        }
        if (expiringItems.isNotEmpty()) {
            reminders += HouseholdReminder(
                category = ReminderCategory.Expiry,
                title = "Grocery expiry reminder",
                message = itemNames(expiringItems.map { it.name }),
            )
        }
    }

    if (preferences.gasRefillEnabled) {
        val gasEstimate = prediction.gasUsageEstimate
        if (gasEstimate != null && gasEstimate.daysRemaining <= preferences.gasRefillLeadDays) {
            reminders += HouseholdReminder(
                category = ReminderCategory.GasRefill,
                title = "Gas refill estimate",
                message = "Your cylinder may need a refill around " +
                    "${formatDate(gasEstimate.expectedRefillDateMillis)} " +
                    "(about ${gasEstimate.daysRemaining} days remaining).",
            )
        }
    }

    return reminders
}

private fun itemNames(names: List<String>): String {
    val shownNames = names.take(MAX_ITEM_NAMES).joinToString()
    val remainingCount = names.size - MAX_ITEM_NAMES
    return if (remainingCount > 0) {
        "$shownNames and $remainingCount more"
    } else {
        shownNames
    }
}

private fun formatDate(dateMillis: Long): String =
    SimpleDateFormat("MMM d", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(dateMillis))

private const val DAY_MILLIS = 86_400_000L
private const val MAX_ITEM_NAMES = 4
