package com.householdbox.app.data.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val id: Int = PROFILE_ID,
    val name: String,
    val email: String,
    val phone: String,
    val updatedAtMillis: Long,
) {
    companion object {
        const val PROFILE_ID = 1
    }
}

@Entity(tableName = "grocery_products")
data class GroceryProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val quantity: String,
    val isChecked: Boolean,
    val stockQuantity: Int?,
    val lowStockThreshold: Int,
    val category: String,
    val unit: String,
    val purchaseDateMillis: Long?,
    val expiryDateMillis: Long?,
    val isShoppingSuggestionDismissed: Boolean,
)

@Entity(
    tableName = "shopping_list_entries",
    foreignKeys = [
        ForeignKey(
            entity = GroceryProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class ShoppingListEntryEntity(
    @PrimaryKey val productId: String,
    val addedAtMillis: Long,
)

@Entity(
    tableName = "grocery_consumptions",
    indices = [Index("productId"), Index("dateMillis")],
)
data class GroceryConsumptionEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productName: String,
    val unit: String,
    val dateMillis: Long,
    val amount: Double,
)

@Entity(tableName = "gas_refills", indices = [Index("dateMillis")])
data class GasRefillEntity(
    @PrimaryKey val id: String,
    val dateMillis: Long,
    val cylinderKg: Double,
    val cost: Double,
)

@Entity(
    tableName = "gas_usage_records",
    foreignKeys = [
        ForeignKey(
            entity = GasRefillEntity::class,
            parentColumns = ["id"],
            childColumns = ["refillId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class GasUsageEntity(
    @PrimaryKey val refillId: String,
    val estimatedDailyUsageKg: Double,
)

@Entity(tableName = "gas_level")
data class GasLevelEntity(
    @PrimaryKey val id: Int = GAS_LEVEL_ID,
    val levelPercent: Int,
    val updatedAtMillis: Long?,
) {
    companion object {
        const val GAS_LEVEL_ID = 1
    }
}

@Entity(tableName = "grocery_expenses", indices = [Index("dateMillis")])
data class GroceryExpenseEntity(
    @PrimaryKey val id: String,
    val dateMillis: Long,
    val amount: Double,
    val note: String,
)

@Entity(tableName = "database_metadata")
data class DatabaseMetadataEntity(
    @PrimaryKey val metaKey: String,
    val metadataValue: String,
)
