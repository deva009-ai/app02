package com.householdbox.app.data

data class GroceryItem(
    val id: String,
    val name: String,
    val quantity: String,
    val isChecked: Boolean = false,
    val stockQuantity: Int? = null,
    val lowStockThreshold: Int = 1,
    val category: String = "Uncategorized",
    val unit: String = "",
    val purchaseDateMillis: Long? = null,
    val expiryDateMillis: Long? = null,
    val isOnShoppingList: Boolean = false,
    val isShoppingSuggestionDismissed: Boolean = false,
)

data class GasRefill(
    val id: String,
    val dateMillis: Long,
    val cylinderKg: Double,
    val cost: Double,
    val estimatedDailyUsageKg: Double? = null,
)

data class GroceryExpense(
    val id: String,
    val dateMillis: Long,
    val amount: Double,
    val note: String,
)

data class GroceryConsumption(
    val id: String,
    val productId: String,
    val productName: String,
    val unit: String,
    val dateMillis: Long,
    val amount: Double,
)

data class NotificationPreferences(
    val lowStockEnabled: Boolean = true,
    val upcomingPurchaseEnabled: Boolean = true,
    val expiryEnabled: Boolean = true,
    val gasRefillEnabled: Boolean = true,
    val purchaseLeadDays: Int = 3,
    val expiryLeadDays: Int = 3,
    val gasRefillLeadDays: Int = 3,
) {
    val hasEnabledReminders: Boolean
        get() = lowStockEnabled ||
            upcomingPurchaseEnabled ||
            expiryEnabled ||
            gasRefillEnabled
}

data class UserProfile(
    val name: String,
    val email: String,
    val phone: String,
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

enum class MeasurementSystem(val label: String) {
    Metric("Metric"),
    Imperial("Imperial"),
}

enum class ThemePreference(val label: String) {
    System("System"),
    Light("Light"),
    Dark("Dark"),
}
