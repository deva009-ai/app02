package com.householdbox.app.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        GroceryProductEntity::class,
        ShoppingListEntryEntity::class,
        GroceryConsumptionEntity::class,
        GasRefillEntity::class,
        GasUsageEntity::class,
        GasLevelEntity::class,
        GroceryExpenseEntity::class,
        DatabaseMetadataEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class HouseholdDatabase : RoomDatabase() {
    abstract fun householdDao(): HouseholdDao

    companion object {
        @Volatile
        private var instance: HouseholdDatabase? = null

        fun getInstance(context: Context): HouseholdDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    HouseholdDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }

        private const val DATABASE_NAME = "household_box.db"
    }
}
