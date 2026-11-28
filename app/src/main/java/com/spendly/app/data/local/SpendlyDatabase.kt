package com.spendly.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CategoryEntity::class,
        MonthlyBudgetEntity::class,
        CategoryBudgetEntity::class,
        ExpenseEntity::class,
        MessageHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SpendlyDatabase : RoomDatabase() {
    abstract fun spendlyDao(): SpendlyDao

    companion object {
        @Volatile
        private var INSTANCE: SpendlyDatabase? = null

        fun getInstance(context: Context): SpendlyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SpendlyDatabase::class.java,
                    "spendly.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
