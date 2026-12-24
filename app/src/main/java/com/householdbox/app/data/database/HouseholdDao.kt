package com.householdbox.app.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update

@Dao
interface HouseholdDao {
    @Query("SELECT * FROM user_profiles WHERE id = ${UserProfileEntity.PROFILE_ID} LIMIT 1")
    suspend fun loadUserProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserProfile(profile: UserProfileEntity)

    @Query("DELETE FROM user_profiles WHERE id = ${UserProfileEntity.PROFILE_ID}")
    suspend fun deleteUserProfile()

    @Query("SELECT * FROM grocery_products ORDER BY name COLLATE NOCASE")
    suspend fun loadGroceryProducts(): List<GroceryProductEntity>

    @Query("SELECT productId FROM shopping_list_entries")
    suspend fun loadShoppingListProductIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryProducts(products: List<GroceryProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryProduct(product: GroceryProductEntity)

    @Update
    suspend fun updateGroceryProduct(product: GroceryProductEntity)

    @Query("DELETE FROM grocery_products WHERE id = :id")
    suspend fun deleteGroceryProduct(id: String)

    @Query("DELETE FROM grocery_products")
    suspend fun deleteAllGroceryProducts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertShoppingListEntries(entries: List<ShoppingListEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveShoppingListEntry(entry: ShoppingListEntryEntity)

    @Query("DELETE FROM shopping_list_entries WHERE productId = :productId")
    suspend fun deleteShoppingListEntry(productId: String)

    @Transaction
    suspend fun replaceGroceryProductsAndShoppingList(
        products: List<GroceryProductEntity>,
        shoppingList: List<ShoppingListEntryEntity>,
    ) {
        deleteAllGroceryProducts()
        insertGroceryProducts(products)
        insertShoppingListEntries(shoppingList)
    }

    @Query("SELECT * FROM grocery_consumptions ORDER BY dateMillis DESC")
    suspend fun loadGroceryConsumptions(): List<GroceryConsumptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryConsumptions(consumptions: List<GroceryConsumptionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryConsumption(consumption: GroceryConsumptionEntity)

    @Update
    suspend fun updateGroceryConsumption(consumption: GroceryConsumptionEntity)

    @Query("DELETE FROM grocery_consumptions WHERE id = :id")
    suspend fun deleteGroceryConsumption(id: String)

    @Query("DELETE FROM grocery_consumptions")
    suspend fun deleteAllGroceryConsumptions()

    @Transaction
    suspend fun replaceGroceryConsumptions(consumptions: List<GroceryConsumptionEntity>) {
        deleteAllGroceryConsumptions()
        insertGroceryConsumptions(consumptions)
    }

    @Query("SELECT * FROM gas_refills ORDER BY dateMillis DESC")
    suspend fun loadGasRefills(): List<GasRefillEntity>

    @Query("SELECT * FROM gas_usage_records")
    suspend fun loadGasUsageRecords(): List<GasUsageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGasRefills(refills: List<GasRefillEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGasRefill(refill: GasRefillEntity)

    @Update
    suspend fun updateGasRefill(refill: GasRefillEntity)

    @Query("DELETE FROM gas_refills WHERE id = :id")
    suspend fun deleteGasRefill(id: String)

    @Query("DELETE FROM gas_refills")
    suspend fun deleteAllGasRefills()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGasUsageRecords(records: List<GasUsageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGasUsageRecord(record: GasUsageEntity)

    @Update
    suspend fun updateGasUsageRecord(record: GasUsageEntity)

    @Query("DELETE FROM gas_usage_records WHERE refillId = :refillId")
    suspend fun deleteGasUsageRecord(refillId: String)

    @Query("DELETE FROM gas_usage_records")
    suspend fun deleteAllGasUsageRecords()

    @Transaction
    suspend fun replaceGasRefills(
        refills: List<GasRefillEntity>,
        usageRecords: List<GasUsageEntity>,
    ) {
        deleteAllGasRefills()
        deleteAllGasUsageRecords()
        insertGasRefills(refills)
        insertGasUsageRecords(usageRecords)
    }

    @Query("SELECT * FROM gas_level WHERE id = ${GasLevelEntity.GAS_LEVEL_ID} LIMIT 1")
    suspend fun loadGasLevel(): GasLevelEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveGasLevel(level: GasLevelEntity)

    @Query("DELETE FROM gas_level WHERE id = ${GasLevelEntity.GAS_LEVEL_ID}")
    suspend fun deleteGasLevel()

    @Query("SELECT * FROM grocery_expenses ORDER BY dateMillis DESC")
    suspend fun loadGroceryExpenses(): List<GroceryExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryExpenses(expenses: List<GroceryExpenseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroceryExpense(expense: GroceryExpenseEntity)

    @Update
    suspend fun updateGroceryExpense(expense: GroceryExpenseEntity)

    @Query("DELETE FROM grocery_expenses WHERE id = :id")
    suspend fun deleteGroceryExpense(id: String)

    @Query("DELETE FROM grocery_expenses")
    suspend fun deleteAllGroceryExpenses()

    @Transaction
    suspend fun replaceGroceryExpenses(expenses: List<GroceryExpenseEntity>) {
        deleteAllGroceryExpenses()
        insertGroceryExpenses(expenses)
    }

    @Query("SELECT metadataValue FROM database_metadata WHERE metaKey = :key LIMIT 1")
    suspend fun loadMetadata(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMetadata(metadata: DatabaseMetadataEntity)
}
