package com.householdbox.app.data.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.householdbox.app.data.GroceryItem
import com.householdbox.app.data.HouseholdRepository
import com.householdbox.app.data.UserProfile
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HouseholdDatabaseTest {
    private lateinit var database: HouseholdDatabase
    private lateinit var dao: HouseholdDao

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, HouseholdDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.householdDao()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun replacesProductsAndShoppingListAndCascadesDeletedProducts() = runBlocking {
        val rice = product("rice")
        val oil = product("oil")
        dao.replaceGroceryProductsAndShoppingList(
            products = listOf(rice, oil),
            shoppingList = listOf(ShoppingListEntryEntity("rice", 10L)),
        )

        assertEquals(listOf("rice"), dao.loadShoppingListProductIds())
        dao.replaceGroceryProductsAndShoppingList(
            products = listOf(oil),
            shoppingList = emptyList(),
        )

        assertEquals(listOf("oil"), dao.loadGroceryProducts().map { it.id })
        assertEquals(emptyList<String>(), dao.loadShoppingListProductIds())
        dao.updateGroceryProduct(oil.copy(name = "Cooking oil"))
        assertEquals("Cooking oil", dao.loadGroceryProducts().single().name)
        dao.deleteGroceryProduct("oil")
        assertEquals(emptyList<GroceryProductEntity>(), dao.loadGroceryProducts())
    }

    @Test
    fun persistsUserConsumptionGasAndExpenseRecordsWithCrudOperations() = runBlocking {
        val profile = UserProfileEntity(name = "Ari", email = "ari@example.com", phone = "5550100", updatedAtMillis = 5L)
        dao.saveUserProfile(profile)
        assertEquals(profile, dao.loadUserProfile())
        dao.deleteUserProfile()
        assertNull(dao.loadUserProfile())

        val gasLevel = GasLevelEntity(levelPercent = 80, updatedAtMillis = 35L)
        dao.saveGasLevel(gasLevel)
        assertEquals(gasLevel, dao.loadGasLevel())
        dao.deleteGasLevel()
        assertNull(dao.loadGasLevel())

        val consumption = GroceryConsumptionEntity("usage", "rice", "Rice", "kg", 20L, 0.5)
        dao.insertGroceryConsumption(consumption)
        dao.updateGroceryConsumption(consumption.copy(amount = 0.75))
        assertEquals(0.75, dao.loadGroceryConsumptions().single().amount, 0.0)
        dao.deleteGroceryConsumption("usage")
        assertEquals(emptyList<GroceryConsumptionEntity>(), dao.loadGroceryConsumptions())

        val refill = GasRefillEntity("refill", 30L, 14.0, 900.0)
        dao.insertGasRefill(refill)
        dao.updateGasRefill(refill.copy(cost = 950.0))
        assertEquals(950.0, dao.loadGasRefills().single().cost, 0.0)
        val gasUsage = GasUsageEntity("refill", 0.4)
        dao.insertGasUsageRecord(gasUsage)
        dao.updateGasUsageRecord(gasUsage.copy(estimatedDailyUsageKg = 0.5))
        assertEquals(0.5, dao.loadGasUsageRecords().single().estimatedDailyUsageKg, 0.0)
        dao.deleteGasUsageRecord("refill")
        assertEquals(emptyList<GasUsageEntity>(), dao.loadGasUsageRecords())
        dao.deleteGasRefill("refill")
        assertEquals(emptyList<GasRefillEntity>(), dao.loadGasRefills())

        val expense = GroceryExpenseEntity("expense", 40L, 25.0, "weekly shop")
        dao.insertGroceryExpense(expense)
        dao.updateGroceryExpense(expense.copy(amount = 30.0))
        assertEquals(30.0, dao.loadGroceryExpenses().single().amount, 0.0)
        dao.deleteGroceryExpense("expense")
        assertEquals(emptyList<GroceryExpenseEntity>(), dao.loadGroceryExpenses())
    }

    @Test
    fun importsLegacyJsonDataOnceAndPreservesNotificationPreferences() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val preferencesName = "household_box_migration_test"
        val preferences = context.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)
        preferences.edit()
            .putString(
                "groceries",
                JSONArray().put(
                    JSONObject()
                        .put("id", "rice")
                        .put("name", "Rice")
                        .put("quantity", "1")
                        .put("isChecked", false)
                        .put("stockQuantity", 3)
                        .put("lowStockThreshold", 1)
                        .put("category", "Pantry")
                        .put("unit", "kg")
                        .put("isOnShoppingList", true),
                ).toString(),
            )
            .putString(
                "grocery_consumption",
                JSONArray().put(
                    JSONObject()
                        .put("id", "use")
                        .put("productId", "rice")
                        .put("productName", "Rice")
                        .put("unit", "kg")
                        .put("dateMillis", 10L)
                        .put("amount", 0.5),
                ).toString(),
            )
            .putString(
                "gas_refills",
                JSONArray().put(
                    JSONObject()
                        .put("id", "refill")
                        .put("dateMillis", 20L)
                        .put("cylinderKg", 14.0)
                        .put("cost", 900.0)
                        .put("estimatedDailyUsageKg", 0.4),
                ).toString(),
            )
            .putString(
                "grocery_expenses",
                JSONArray().put(
                    JSONObject()
                        .put("id", "expense")
                        .put("dateMillis", 30L)
                        .put("amount", 50.0)
                        .put("note", "market"),
                ).toString(),
            )
            .putInt("gas_level_percent", 75)
            .putLong("gas_level_updated_at", 25L)
            .putBoolean("notifications_low_stock", false)
            .commit()

        val repository = HouseholdRepository(
            context = context,
            databaseOverride = database,
            preferencesName = preferencesName,
        )
        repository.migrateLegacyData()

        assertEquals(true, repository.loadGroceries().single().isOnShoppingList)
        assertEquals(0.5, repository.loadGroceryConsumptions().single().amount, 0.0)
        assertEquals(
            0.4,
            requireNotNull(repository.loadGasRefills().single().estimatedDailyUsageKg),
            0.0,
        )
        assertEquals(50.0, repository.loadGroceryExpenses().single().amount, 0.0)
        assertEquals(75, repository.loadGasLevelPercent())
        assertEquals(25L, requireNotNull(repository.loadGasLevelUpdatedAtMillis()))
        assertEquals(false, repository.loadNotificationPreferences().lowStockEnabled)
        assertNull(preferences.getString("groceries", null))

        repository.saveGroceries(listOf(GroceryItem("oats", "Oats", "1")))
        repository.migrateLegacyData()
        assertEquals(listOf("oats"), repository.loadGroceries().map { it.id })
        preferences.edit().clear().commit()
    }

    private fun product(id: String) = GroceryProductEntity(
        id = id,
        name = id,
        quantity = "1",
        isChecked = false,
        stockQuantity = 1,
        lowStockThreshold = 1,
        category = "Pantry",
        unit = "kg",
        purchaseDateMillis = 1L,
        expiryDateMillis = null,
        isShoppingSuggestionDismissed = false,
    )
}
