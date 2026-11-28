package com.spendly.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SpendlyDao {

    // Categories
    @Query("SELECT * FROM categories WHERE isActive = 1 ORDER BY isCustom ASC, name ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE isActive = 1")
    suspend fun getActiveCategories(): List<CategoryEntity>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategories(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    // Monthly Budgets
    @Query("SELECT * FROM monthly_budgets WHERE month = :month LIMIT 1")
    fun observeMonthlyBudget(month: String): Flow<MonthlyBudgetEntity?>

    @Query("SELECT * FROM monthly_budgets ORDER BY month DESC")
    fun observeAllMonthlyBudgets(): Flow<List<MonthlyBudgetEntity>>

    @Query("SELECT * FROM monthly_budgets WHERE month = :month LIMIT 1")
    suspend fun getMonthlyBudget(month: String): MonthlyBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMonthlyBudget(budget: MonthlyBudgetEntity)

    @Query("DELETE FROM monthly_budgets")
    suspend fun deleteAllMonthlyBudgets()

    // Category Budgets
    @Query("SELECT * FROM category_budgets WHERE month = :month")
    fun observeCategoryBudgetsForMonth(month: String): Flow<List<CategoryBudgetEntity>>

    @Query("SELECT * FROM category_budgets WHERE month = :month")
    suspend fun getCategoryBudgetsForMonth(month: String): List<CategoryBudgetEntity>

    @Query("SELECT * FROM category_budgets WHERE categoryId = :categoryId AND month = :month LIMIT 1")
    suspend fun getCategoryBudget(categoryId: String, month: String): CategoryBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryBudget(budget: CategoryBudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategoryBudgets(budgets: List<CategoryBudgetEntity>)

    @Query("DELETE FROM category_budgets WHERE categoryId = :categoryId")
    suspend fun deleteCategoryBudgetsForCategory(categoryId: String)

    @Query("DELETE FROM category_budgets")
    suspend fun deleteAllCategoryBudgets()

    // Expenses
    @Query("SELECT * FROM expenses WHERE month = :month ORDER BY expenseDate DESC, createdAt DESC")
    fun observeExpensesForMonth(month: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY expenseDate DESC, createdAt DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE categoryId = :categoryId AND month = :month")
    suspend fun getExpensesForCategoryMonth(categoryId: String, month: String): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: String)

    @Query("DELETE FROM expenses")
    suspend fun deleteAllExpenses()

    // Message History
    @Query("SELECT * FROM message_history ORDER BY createdAt DESC LIMIT 50")
    fun observeMessageHistory(): Flow<List<MessageHistoryEntity>>

    @Query("SELECT body FROM message_history ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecentMessageBodies(limit: Int): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessageHistory(message: MessageHistoryEntity)

    @Query("DELETE FROM message_history")
    suspend fun deleteAllMessageHistory()
}
