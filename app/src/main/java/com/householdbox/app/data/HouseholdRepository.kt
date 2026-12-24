package com.householdbox.app.data

import android.content.Context
import androidx.room.withTransaction
import com.householdbox.app.data.database.DatabaseMetadataEntity
import com.householdbox.app.data.database.GasLevelEntity
import com.householdbox.app.data.database.GasRefillEntity
import com.householdbox.app.data.database.GasUsageEntity
import com.householdbox.app.data.database.GroceryConsumptionEntity
import com.householdbox.app.data.database.GroceryExpenseEntity
import com.householdbox.app.data.database.GroceryProductEntity
import com.householdbox.app.data.database.HouseholdDatabase
import com.householdbox.app.data.database.ShoppingListEntryEntity
import com.householdbox.app.data.database.UserProfileEntity
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

class HouseholdRepository(
    context: Context,
    databaseOverride: HouseholdDatabase? = null,
    preferencesName: String = PREFERENCES_NAME,
) {
    private val appContext = context.applicationContext
    private val database = databaseOverride ?: HouseholdDatabase.getInstance(appContext)
    private val dao = database.householdDao()
    private val preferences =
        appContext.getSharedPreferences(preferencesName, Context.MODE_PRIVATE)

    suspend fun migrateLegacyData() {
        database.withTransaction {
            if (dao.loadMetadata(LEGACY_IMPORT_KEY) != null) return@withTransaction

            val groceries = readLegacyGroceries()
            dao.deleteAllGroceryProducts()
            dao.insertGroceryProducts(groceries.map { it.toEntity() })
            dao.insertShoppingListEntries(
                groceries
                    .filter { it.isOnShoppingList }
                    .map { ShoppingListEntryEntity(it.id, System.currentTimeMillis()) },
            )
            dao.deleteAllGroceryConsumptions()
            dao.insertGroceryConsumptions(readLegacyConsumptions().map { it.toEntity() })
            val legacyRefills = readLegacyGasRefills()
            dao.deleteAllGasRefills()
            dao.deleteAllGasUsageRecords()
            dao.insertGasRefills(legacyRefills.map { it.toEntity() })
            dao.insertGasUsageRecords(legacyRefills.mapNotNull { it.toGasUsageEntity() })
            dao.deleteAllGroceryExpenses()
            dao.insertGroceryExpenses(readLegacyGroceryExpenses().map { it.toEntity() })
            val legacyGasLevel = loadLegacyGasLevel()
            if (legacyGasLevel != null) dao.saveGasLevel(legacyGasLevel)
            dao.saveMetadata(DatabaseMetadataEntity(LEGACY_IMPORT_KEY, "complete"))
        }

        preferences.edit()
            .remove(GROCERIES_KEY)
            .remove(GAS_REFILLS_KEY)
            .remove(GROCERY_EXPENSES_KEY)
            .remove(GROCERY_CONSUMPTION_KEY)
            .remove(GAS_LEVEL_KEY)
            .remove(GAS_LEVEL_UPDATED_AT_KEY)
            .apply()
    }

    suspend fun loadUserProfile(): UserProfile? =
        dao.loadUserProfile()?.let {
            UserProfile(it.name, it.email, it.phone, it.updatedAtMillis)
        }

    suspend fun saveUserProfile(profile: UserProfile) {
        require(profile.name.isNotBlank()) { "Profile name cannot be blank" }
        require(profile.email.isNotBlank()) { "Profile email cannot be blank" }
        require(profile.phone.isNotBlank()) { "Profile phone cannot be blank" }
        dao.saveUserProfile(
            UserProfileEntity(
                name = profile.name.trim(),
                email = profile.email.trim(),
                phone = profile.phone.trim(),
                updatedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun deleteUserProfile() = dao.deleteUserProfile()

    suspend fun loadGroceries(): List<GroceryItem> {
        val (products, shoppingProductIds) = database.withTransaction {
            dao.loadGroceryProducts() to dao.loadShoppingListProductIds().toSet()
        }
        return products.map { item ->
            item.toModel(isOnShoppingList = item.id in shoppingProductIds)
        }
    }

    suspend fun saveGroceries(items: List<GroceryItem>) {
        dao.replaceGroceryProductsAndShoppingList(
            products = items.map { it.toEntity() },
            shoppingList = items
                .filter { it.isOnShoppingList }
                .map { ShoppingListEntryEntity(it.id, System.currentTimeMillis()) },
        )
    }

    suspend fun upsertGroceryProduct(item: GroceryItem) {
        database.withTransaction {
            dao.insertGroceryProduct(item.toEntity())
            if (item.isOnShoppingList) {
                dao.saveShoppingListEntry(
                    ShoppingListEntryEntity(item.id, System.currentTimeMillis()),
                )
            } else {
                dao.deleteShoppingListEntry(item.id)
            }
        }
    }

    suspend fun deleteGroceryProduct(id: String) = dao.deleteGroceryProduct(id)

    suspend fun loadGasRefills(): List<GasRefill> {
        val (refills, usageByRefill) = database.withTransaction {
            val usage = dao.loadGasUsageRecords().associate {
                it.refillId to it.estimatedDailyUsageKg
            }
            dao.loadGasRefills() to usage
        }
        return refills.map {
            GasRefill(
                it.id,
                it.dateMillis,
                it.cylinderKg,
                it.cost,
                usageByRefill[it.id],
            )
        }
    }

    suspend fun saveGasRefills(refills: List<GasRefill>) {
        requireValidGasRefills(refills)
        dao.replaceGasRefills(
            refills = refills.map { it.toEntity() },
            usageRecords = refills.mapNotNull { it.toGasUsageEntity() },
        )
    }

    suspend fun saveGasRefillsAndLevel(
        refills: List<GasRefill>,
        level: Int,
        updatedAtMillis: Long,
    ) {
        requireValidGasRefills(refills)
        require(level in 0..100) { "Gas level must be between 0 and 100 percent" }
        require(updatedAtMillis >= 0) { "Gas level timestamp must be non-negative" }
        require(updatedAtMillis <= System.currentTimeMillis()) {
            "Gas level timestamp cannot be in the future"
        }
        database.withTransaction {
            dao.deleteAllGasRefills()
            dao.deleteAllGasUsageRecords()
            dao.insertGasRefills(refills.map { it.toEntity() })
            dao.insertGasUsageRecords(refills.mapNotNull { it.toGasUsageEntity() })
            dao.saveGasLevel(GasLevelEntity(levelPercent = level, updatedAtMillis = updatedAtMillis))
        }
    }

    suspend fun upsertGasRefill(refill: GasRefill) {
        requireValidGasRefills(listOf(refill))
        database.withTransaction {
            dao.insertGasRefill(refill.toEntity())
            val usageRecord = refill.toGasUsageEntity()
            if (usageRecord == null) {
                dao.deleteGasUsageRecord(refill.id)
            } else {
                dao.insertGasUsageRecord(usageRecord)
            }
        }
    }

    suspend fun deleteGasRefill(id: String) = dao.deleteGasRefill(id)

    suspend fun loadGroceryExpenses(): List<GroceryExpense> =
        dao.loadGroceryExpenses().map {
            GroceryExpense(it.id, it.dateMillis, it.amount, it.note)
        }

    suspend fun saveGroceryExpenses(expenses: List<GroceryExpense>) {
        dao.replaceGroceryExpenses(expenses.map { it.toEntity() })
    }

    suspend fun upsertGroceryExpense(expense: GroceryExpense) {
        dao.insertGroceryExpense(expense.toEntity())
    }

    suspend fun deleteGroceryExpense(id: String) = dao.deleteGroceryExpense(id)

    suspend fun loadGroceryConsumptions(): List<GroceryConsumption> =
        dao.loadGroceryConsumptions().map {
            GroceryConsumption(it.id, it.productId, it.productName, it.unit, it.dateMillis, it.amount)
        }

    suspend fun saveGroceryConsumptions(consumptions: List<GroceryConsumption>) {
        dao.replaceGroceryConsumptions(consumptions.map { it.toEntity() })
    }

    suspend fun upsertGroceryConsumption(consumption: GroceryConsumption) {
        dao.insertGroceryConsumption(consumption.toEntity())
    }

    suspend fun deleteGroceryConsumption(id: String) = dao.deleteGroceryConsumption(id)

    suspend fun loadGasLevelPercent(): Int? = dao.loadGasLevel()?.levelPercent

    suspend fun loadGasLevelUpdatedAtMillis(): Long? = dao.loadGasLevel()?.updatedAtMillis

    suspend fun saveGasLevelPercent(
        level: Int,
        updatedAtMillis: Long = System.currentTimeMillis(),
    ) {
        require(level in 0..100) { "Gas level must be between 0 and 100 percent" }
        require(updatedAtMillis >= 0) { "Gas level timestamp must be non-negative" }
        require(updatedAtMillis <= System.currentTimeMillis()) {
            "Gas level timestamp cannot be in the future"
        }
        dao.saveGasLevel(
            GasLevelEntity(
                levelPercent = level,
                updatedAtMillis = updatedAtMillis,
            ),
        )
    }

    suspend fun deleteGasLevel() = dao.deleteGasLevel()

    fun loadNotificationPreferences(): NotificationPreferences =
        NotificationPreferences(
            lowStockEnabled = preferences.getBoolean(LOW_STOCK_NOTIFICATIONS_KEY, true),
            upcomingPurchaseEnabled =
                preferences.getBoolean(UPCOMING_PURCHASE_NOTIFICATIONS_KEY, true),
            expiryEnabled = preferences.getBoolean(EXPIRY_NOTIFICATIONS_KEY, true),
            gasRefillEnabled = preferences.getBoolean(GAS_REFILL_NOTIFICATIONS_KEY, true),
            purchaseLeadDays = preferences.getInt(PURCHASE_LEAD_DAYS_KEY, 3).coerceIn(1, 30),
            expiryLeadDays = preferences.getInt(EXPIRY_LEAD_DAYS_KEY, 3).coerceIn(1, 30),
            gasRefillLeadDays = preferences.getInt(GAS_REFILL_LEAD_DAYS_KEY, 3).coerceIn(1, 30),
        )

    fun saveNotificationPreferences(value: NotificationPreferences) {
        require(value.purchaseLeadDays in 1..30) { "Purchase reminder days must be from 1 to 30" }
        require(value.expiryLeadDays in 1..30) { "Expiry reminder days must be from 1 to 30" }
        require(value.gasRefillLeadDays in 1..30) { "Gas reminder days must be from 1 to 30" }
        preferences.edit()
            .putBoolean(LOW_STOCK_NOTIFICATIONS_KEY, value.lowStockEnabled)
            .putBoolean(UPCOMING_PURCHASE_NOTIFICATIONS_KEY, value.upcomingPurchaseEnabled)
            .putBoolean(EXPIRY_NOTIFICATIONS_KEY, value.expiryEnabled)
            .putBoolean(GAS_REFILL_NOTIFICATIONS_KEY, value.gasRefillEnabled)
            .putInt(PURCHASE_LEAD_DAYS_KEY, value.purchaseLeadDays)
            .putInt(EXPIRY_LEAD_DAYS_KEY, value.expiryLeadDays)
            .putInt(GAS_REFILL_LEAD_DAYS_KEY, value.gasRefillLeadDays)
            .apply()
    }

    fun loadHouseholdName(): String =
        preferences.getString(HOUSEHOLD_NAME_KEY, DEFAULT_HOUSEHOLD_NAME)
            ?: DEFAULT_HOUSEHOLD_NAME

    fun saveHouseholdName(name: String) {
        val normalizedName = name.trim()
        require(normalizedName.length in 2..60) {
            "Household name must be between 2 and 60 characters."
        }
        preferences.edit().putString(HOUSEHOLD_NAME_KEY, normalizedName).apply()
    }

    fun loadMeasurementSystem(): MeasurementSystem =
        MeasurementSystem.values().firstOrNull {
            it.name == preferences.getString(MEASUREMENT_SYSTEM_KEY, null)
        } ?: MeasurementSystem.Metric

    fun saveMeasurementSystem(value: MeasurementSystem) {
        preferences.edit().putString(MEASUREMENT_SYSTEM_KEY, value.name).apply()
    }

    fun loadThemePreference(): ThemePreference =
        ThemePreference.values().firstOrNull {
            it.name == preferences.getString(THEME_PREFERENCE_KEY, null)
        } ?: ThemePreference.System

    fun saveThemePreference(value: ThemePreference) {
        preferences.edit().putString(THEME_PREFERENCE_KEY, value.name).apply()
    }

    private fun readLegacyGroceries(): List<GroceryItem> =
        readLegacyArray(GROCERIES_KEY).let { array ->
            List(array.length()) { index ->
                val item = array.getJSONObject(index)
                GroceryItem(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    quantity = item.getString("quantity"),
                    isChecked = item.getBoolean("isChecked"),
                    stockQuantity = item.optionalInt("stockQuantity"),
                    lowStockThreshold = item.optInt("lowStockThreshold", 1),
                    category = if (item.has("category") && !item.isNull("category")) {
                        item.getString("category")
                    } else {
                        "Uncategorized"
                    },
                    unit = if (item.has("unit") && !item.isNull("unit")) {
                        item.getString("unit")
                    } else {
                        ""
                    },
                    purchaseDateMillis = item.optionalLong("purchaseDateMillis"),
                    expiryDateMillis = item.optionalLong("expiryDateMillis"),
                    isOnShoppingList = if (item.has("isOnShoppingList")) {
                        item.getBoolean("isOnShoppingList")
                    } else {
                        item.getBoolean("isChecked")
                    },
                    isShoppingSuggestionDismissed =
                        item.optBoolean("isShoppingSuggestionDismissed", false),
                )
            }
        }

    private fun readLegacyGasRefills(): List<GasRefill> =
        readLegacyArray(GAS_REFILLS_KEY).let { array ->
            List(array.length()) { index ->
                val refill = array.getJSONObject(index)
                GasRefill(
                    id = refill.getString("id"),
                    dateMillis = refill.getLong("dateMillis"),
                    cylinderKg = refill.getDouble("cylinderKg"),
                    cost = refill.getDouble("cost"),
                    estimatedDailyUsageKg = refill.optionalDouble("estimatedDailyUsageKg"),
                )
            }
        }

    private fun readLegacyGroceryExpenses(): List<GroceryExpense> =
        readLegacyArray(GROCERY_EXPENSES_KEY).let { array ->
            List(array.length()) { index ->
                val expense = array.getJSONObject(index)
                GroceryExpense(
                    id = expense.getString("id"),
                    dateMillis = expense.getLong("dateMillis"),
                    amount = expense.getDouble("amount"),
                    note = expense.getString("note"),
                )
            }
        }

    private fun readLegacyConsumptions(): List<GroceryConsumption> =
        readLegacyArray(GROCERY_CONSUMPTION_KEY).let { array ->
            List(array.length()) { index ->
                val consumption = array.getJSONObject(index)
                GroceryConsumption(
                    id = consumption.getString("id"),
                    productId = consumption.getString("productId"),
                    productName = consumption.getString("productName"),
                    unit = consumption.getString("unit"),
                    dateMillis = consumption.getLong("dateMillis"),
                    amount = consumption.getDouble("amount"),
                )
            }
        }

    private fun loadLegacyGasLevel(): GasLevelEntity? {
        if (!preferences.contains(GAS_LEVEL_KEY)) return null
        val level = preferences.getInt(GAS_LEVEL_KEY, -1)
        require(level in 0..100) { "Saved gas level is outside the 0–100 percent range" }
        val updatedAtMillis = if (preferences.contains(GAS_LEVEL_UPDATED_AT_KEY)) {
            preferences.getLong(GAS_LEVEL_UPDATED_AT_KEY, -1L).also {
                require(it >= 0) { "Saved gas level timestamp is invalid" }
            }
        } else {
            null
        }
        return GasLevelEntity(levelPercent = level, updatedAtMillis = updatedAtMillis)
    }

    private fun requireValidGasRefills(refills: List<GasRefill>) {
        refills.forEach { refill ->
            require(isValidGasRefillRecord(refill)) {
                "Gas refill ${refill.id} has an invalid date, capacity, usage, or cost."
            }
        }
    }

    private fun readLegacyArray(key: String): JSONArray {
        val stored = preferences.getString(key, null) ?: return JSONArray()
        return try {
            JSONArray(stored)
        } catch (error: JSONException) {
            throw IllegalStateException("Saved household data is invalid for $key", error)
        }
    }

    private fun GroceryItem.toEntity() =
        GroceryProductEntity(
            id = id,
            name = name,
            quantity = quantity,
            isChecked = isChecked,
            stockQuantity = stockQuantity,
            lowStockThreshold = lowStockThreshold,
            category = category,
            unit = unit,
            purchaseDateMillis = purchaseDateMillis,
            expiryDateMillis = expiryDateMillis,
            isShoppingSuggestionDismissed = isShoppingSuggestionDismissed,
        )

    private fun GroceryProductEntity.toModel(isOnShoppingList: Boolean) =
        GroceryItem(
            id = id,
            name = name,
            quantity = quantity,
            isChecked = isChecked,
            stockQuantity = stockQuantity,
            lowStockThreshold = lowStockThreshold,
            category = category,
            unit = unit,
            purchaseDateMillis = purchaseDateMillis,
            expiryDateMillis = expiryDateMillis,
            isOnShoppingList = isOnShoppingList,
            isShoppingSuggestionDismissed = isShoppingSuggestionDismissed,
        )

    private fun GasRefill.toEntity() = GasRefillEntity(id, dateMillis, cylinderKg, cost)

    private fun GasRefill.toGasUsageEntity(): GasUsageEntity? =
        estimatedDailyUsageKg?.let { GasUsageEntity(id, it) }

    private fun GroceryExpense.toEntity() = GroceryExpenseEntity(id, dateMillis, amount, note)

    private fun GroceryConsumption.toEntity() =
        GroceryConsumptionEntity(id, productId, productName, unit, dateMillis, amount)

    private fun JSONObject.optionalLong(key: String): Long? =
        if (has(key) && !isNull(key)) getLong(key) else null

    private fun JSONObject.optionalDouble(key: String): Double? =
        if (has(key) && !isNull(key)) getDouble(key) else null

    private fun JSONObject.optionalInt(key: String): Int? =
        if (has(key) && !isNull(key)) getInt(key) else null

    private companion object {
        const val PREFERENCES_NAME = "household_box"
        const val LEGACY_IMPORT_KEY = "legacy_shared_preferences_imported"
        const val GROCERIES_KEY = "groceries"
        const val GAS_REFILLS_KEY = "gas_refills"
        const val GROCERY_EXPENSES_KEY = "grocery_expenses"
        const val GROCERY_CONSUMPTION_KEY = "grocery_consumption"
        const val GAS_LEVEL_KEY = "gas_level_percent"
        const val GAS_LEVEL_UPDATED_AT_KEY = "gas_level_updated_at"
        const val LOW_STOCK_NOTIFICATIONS_KEY = "notifications_low_stock"
        const val UPCOMING_PURCHASE_NOTIFICATIONS_KEY = "notifications_upcoming_purchase"
        const val EXPIRY_NOTIFICATIONS_KEY = "notifications_expiry"
        const val GAS_REFILL_NOTIFICATIONS_KEY = "notifications_gas_refill"
        const val PURCHASE_LEAD_DAYS_KEY = "notifications_purchase_lead_days"
        const val EXPIRY_LEAD_DAYS_KEY = "notifications_expiry_lead_days"
        const val GAS_REFILL_LEAD_DAYS_KEY = "notifications_gas_refill_lead_days"
        const val HOUSEHOLD_NAME_KEY = "household_name"
        const val MEASUREMENT_SYSTEM_KEY = "measurement_system"
        const val THEME_PREFERENCE_KEY = "theme_preference"
        const val DEFAULT_HOUSEHOLD_NAME = "My Household"
    }
}
