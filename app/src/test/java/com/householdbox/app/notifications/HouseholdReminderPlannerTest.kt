package com.householdbox.app.notifications

import com.householdbox.app.data.GasRefill
import com.householdbox.app.data.GroceryConsumption
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.data.NotificationPreferences
import org.junit.Assert.assertEquals
import org.junit.Test

class HouseholdReminderPlannerTest {
    @Test
    fun plansLowStockPurchaseExpiryAndGasRemindersWithinConfiguredWindows() {
        val now = DAY_MILLIS * 100 + 12 * 60 * 60 * 1000
        val lowStockItem = GroceryItem(
            id = "flour",
            name = "Flour",
            quantity = "1",
            stockQuantity = 0,
            lowStockThreshold = 1,
        )
        val purchaseItem = GroceryItem(
            id = "rice",
            name = "Rice",
            quantity = "1",
            stockQuantity = 4,
            lowStockThreshold = 1,
        )
        val expiryItem = GroceryItem(
            id = "milk",
            name = "Milk",
            quantity = "1",
            expiryDateMillis = DAY_MILLIS * 102,
        )
        val reminders = planHouseholdReminders(
            groceries = listOf(lowStockItem, purchaseItem, expiryItem),
            consumptions = listOf(
                GroceryConsumption("one", "rice", "Rice", "kg", DAY_MILLIS * 98, 1.0),
                GroceryConsumption("two", "rice", "Rice", "kg", DAY_MILLIS * 99, 1.0),
                GroceryConsumption("three", "rice", "Rice", "kg", DAY_MILLIS * 100, 1.0),
            ),
            groceryExpenses = emptyList(),
            gasRefills = listOf(
                GasRefill(
                    id = "current",
                    dateMillis = DAY_MILLIS * 99 + 12 * 60 * 60 * 1000,
                    cylinderKg = 2.0,
                    cost = 900.0,
                    estimatedDailyUsageKg = 0.5,
                ),
            ),
            gasLevelPercent = 100,
            gasLevelUpdatedAtMillis = DAY_MILLIS * 99 + 12 * 60 * 60 * 1000,
            preferences = NotificationPreferences(),
            nowMillis = now,
        )

        assertEquals(
            setOf(
                ReminderCategory.LowStock,
                ReminderCategory.UpcomingPurchase,
                ReminderCategory.Expiry,
                ReminderCategory.GasRefill,
            ),
            reminders.map { it.category }.toSet(),
        )
        assertEquals(true, reminders.single { it.category == ReminderCategory.LowStock }
            .message.contains("Flour"))
        assertEquals(true, reminders.single { it.category == ReminderCategory.UpcomingPurchase }
            .message.contains("Rice"))
    }

    @Test
    fun disabledCategoriesDoNotProduceReminders() {
        val reminders = planHouseholdReminders(
            groceries = listOf(
                GroceryItem(
                    id = "sugar",
                    name = "Sugar",
                    quantity = "1",
                    stockQuantity = 0,
                    expiryDateMillis = DAY_MILLIS * 100,
                ),
            ),
            consumptions = emptyList(),
            groceryExpenses = emptyList(),
            gasRefills = emptyList(),
            gasLevelPercent = null,
            gasLevelUpdatedAtMillis = null,
            preferences = NotificationPreferences(
                lowStockEnabled = false,
                upcomingPurchaseEnabled = false,
                expiryEnabled = false,
                gasRefillEnabled = false,
            ),
            nowMillis = DAY_MILLIS * 100 + 12 * 60 * 60 * 1000,
        )

        assertEquals(emptyList<HouseholdReminder>(), reminders)
    }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
    }
}
