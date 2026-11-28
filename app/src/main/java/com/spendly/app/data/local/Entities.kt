package com.spendly.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String,
    val description: String? = null,
    val isCustom: Boolean = false,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "monthly_budgets")
data class MonthlyBudgetEntity(
    @PrimaryKey val month: String, // YYYY-MM
    val totalIncome: String,       // BigDecimal string
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "category_budgets",
    indices = [Index(value = ["categoryId", "month"], unique = true)]
)
data class CategoryBudgetEntity(
    @PrimaryKey val id: String,
    val categoryId: String,
    val categoryName: String,
    val month: String,             // YYYY-MM
    val plannedAmount: String,     // BigDecimal string
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["month"]),
        Index(value = ["categoryId", "month"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val amount: String,            // BigDecimal string
    val categoryId: String,
    val categoryName: String,
    val paymentMethod: String,     // CASH, UPI, CARD
    val expenseDate: String,       // YYYY-MM-DD
    val month: String,             // YYYY-MM
    val description: String,
    val notes: String? = null,
    val merchant: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "message_history")
data class MessageHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val categoryName: String,
    val budgetStatus: String,
    val createdAt: Long = System.currentTimeMillis()
)
