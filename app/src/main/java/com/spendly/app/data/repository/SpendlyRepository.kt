package com.spendly.app.data.repository

import androidx.room.withTransaction
import com.spendly.app.data.local.CategoryBudgetEntity
import com.spendly.app.data.local.CategoryEntity
import com.spendly.app.data.local.ExpenseEntity
import com.spendly.app.data.local.MessageHistoryEntity
import com.spendly.app.data.local.MonthlyBudgetEntity
import com.spendly.app.data.local.SpendlyDatabase
import com.spendly.app.domain.ExpenseCalculationResult
import com.spendly.app.domain.GeneratedNotificationMessage
import com.spendly.app.domain.PaymentMethod
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.domain.SpendlyMessageGenerator
import com.spendly.app.domain.SpendlyValidators
import com.spendly.app.domain.ValidationResult
import kotlinx.coroutines.flow.Flow
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

sealed interface ExpenseActionResult {
    data class Success(
        val calculation: ExpenseCalculationResult,
        val notification: GeneratedNotificationMessage
    ) : ExpenseActionResult

    data class Error(val message: String) : ExpenseActionResult
}

sealed interface SimpleActionResult {
    data object Success : SimpleActionResult
    data class Error(val message: String) : SimpleActionResult
}

class SpendlyRepository(private val database: SpendlyDatabase) {
    private val dao = database.spendlyDao()

    fun observeActiveCategories(): Flow<List<CategoryEntity>> = dao.observeActiveCategories()

    fun observeMonthlyBudget(month: String): Flow<MonthlyBudgetEntity?> =
        dao.observeMonthlyBudget(month)

    fun observeAllMonthlyBudgets(): Flow<List<MonthlyBudgetEntity>> =
        dao.observeAllMonthlyBudgets()

    fun observeCategoryBudgetsForMonth(month: String): Flow<List<CategoryBudgetEntity>> =
        dao.observeCategoryBudgetsForMonth(month)

    fun observeExpensesForMonth(month: String): Flow<List<ExpenseEntity>> =
        dao.observeExpensesForMonth(month)

    fun observeAllExpenses(): Flow<List<ExpenseEntity>> = dao.observeAllExpenses()

    fun observeMessageHistory(): Flow<List<MessageHistoryEntity>> = dao.observeMessageHistory()

    suspend fun ensureDefaultCategories() {
        if (dao.getCategoryCount() == 0) {
            val now = System.currentTimeMillis()
            val defaults = SpendlyConfig.DEFAULT_CATEGORIES.map { (name, icon) ->
                CategoryEntity(
                    id = UUID.randomUUID().toString(),
                    name = name,
                    icon = icon,
                    isCustom = false,
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
            }
            dao.upsertCategories(defaults)
        }
    }

    suspend fun setMonthlyBudget(
        month: String,
        rawIncome: String,
        notes: String?
    ): SimpleActionResult {
        when (val validation = SpendlyValidators.validatePlannedAmount(rawIncome)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(validation.message)
            ValidationResult.Valid -> Unit
        }
        val income = SpendlyCalculations.toDecimal(rawIncome)
        val existing = dao.getMonthlyBudget(month)
        val now = System.currentTimeMillis()
        dao.upsertMonthlyBudget(
            MonthlyBudgetEntity(
                month = month,
                totalIncome = income.toPlainString(),
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        return SimpleActionResult.Success
    }

    suspend fun createCategory(
        name: String,
        icon: String,
        month: String,
        rawPlannedAmount: String
    ): SimpleActionResult {
        when (val nameCheck = SpendlyValidators.validateCategoryName(name)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(nameCheck.message)
            ValidationResult.Valid -> Unit
        }
        val trimmedName = name.trim()
        val existing = dao.getActiveCategories()
        if (existing.any { it.name.equals(trimmedName, ignoreCase = true) }) {
            return SimpleActionResult.Error("A category named '$trimmedName' already exists.")
        }

        val planned = if (rawPlannedAmount.isBlank()) {
            BigDecimal.ZERO.setScale(2)
        } else {
            when (val amountCheck = SpendlyValidators.validatePlannedAmount(rawPlannedAmount)) {
                is ValidationResult.Invalid -> return SimpleActionResult.Error(amountCheck.message)
                ValidationResult.Valid -> SpendlyCalculations.toDecimal(rawPlannedAmount)
            }
        }

        val now = System.currentTimeMillis()
        val categoryId = UUID.randomUUID().toString()
        val resolvedIcon = icon.trim().ifEmpty { SpendlyConfig.emojiForCategory(trimmedName) }

        database.withTransaction {
            dao.upsertCategory(
                CategoryEntity(
                    id = categoryId,
                    name = trimmedName,
                    icon = resolvedIcon,
                    isCustom = true,
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
            if (planned > BigDecimal.ZERO) {
                dao.upsertCategoryBudget(
                    CategoryBudgetEntity(
                        id = UUID.randomUUID().toString(),
                        categoryId = categoryId,
                        categoryName = trimmedName,
                        month = month,
                        plannedAmount = planned.toPlainString(),
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
        return SimpleActionResult.Success
    }

    suspend fun setCategoryBudget(
        category: CategoryEntity,
        month: String,
        rawPlannedAmount: String
    ): SimpleActionResult {
        when (val validation = SpendlyValidators.validatePlannedAmount(rawPlannedAmount)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(validation.message)
            ValidationResult.Valid -> Unit
        }
        val amount = SpendlyCalculations.toDecimal(rawPlannedAmount)
        val existing = dao.getCategoryBudget(category.id, month)
        val now = System.currentTimeMillis()
        dao.upsertCategoryBudget(
            CategoryBudgetEntity(
                id = existing?.id ?: UUID.randomUUID().toString(),
                categoryId = category.id,
                categoryName = category.name,
                month = month,
                plannedAmount = amount.toPlainString(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        return SimpleActionResult.Success
    }

    suspend fun deleteCategory(categoryId: String) {
        database.withTransaction {
            dao.deleteCategoryBudgetsForCategory(categoryId)
            dao.deleteCategoryById(categoryId)
        }
    }

    /**
     * Enforces Spendly spec section 20 order:
     * Validate -> Calculate -> Save -> Generate message -> Persist history
     */
    suspend fun createExpense(
        rawAmount: String,
        category: CategoryEntity,
        paymentMethod: PaymentMethod,
        expenseDate: LocalDate,
        description: String,
        merchant: String? = null,
        notes: String? = null
    ): ExpenseActionResult {
        // 1. Validate
        val validation = SpendlyValidators.validateExpenseInput(
            rawAmount = rawAmount,
            categoryName = category.name,
            paymentMethod = paymentMethod.code,
            expenseDate = expenseDate,
            description = description
        )
        if (validation is ValidationResult.Invalid) {
            return ExpenseActionResult.Error(validation.message)
        }

        val amount = SpendlyCalculations.toDecimal(rawAmount)
        val month = SpendlyCalculations.getMonthKey(expenseDate)

        // 2. Calculate impact before saving
        val existingExpenses = dao.getExpensesForCategoryMonth(category.id, month)
        val previousSpending = existingExpenses.fold(BigDecimal.ZERO.setScale(2)) { acc, item ->
            acc + SpendlyCalculations.toDecimal(item.amount)
        }
        val budgetEntity = dao.getCategoryBudget(category.id, month)
        val categoryBudget = budgetEntity?.let { SpendlyCalculations.toDecimal(it.plannedAmount) }
            ?: BigDecimal.ZERO.setScale(2)

        val calculation = SpendlyCalculations.calculateExpenseImpact(
            category = category.name,
            categoryBudget = categoryBudget,
            previousSpending = previousSpending,
            newExpense = amount,
            paymentMethod = paymentMethod
        )

        // 3. Save expense
        val now = System.currentTimeMillis()
        val expenseEntity = ExpenseEntity(
            id = UUID.randomUUID().toString(),
            amount = calculation.expenseAmount.toPlainString(),
            categoryId = category.id,
            categoryName = category.name,
            paymentMethod = paymentMethod.code,
            expenseDate = expenseDate.toString(),
            month = month,
            description = description.trim(),
            merchant = merchant?.trim()?.takeIf { it.isNotEmpty() },
            notes = notes?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now
        )
        dao.insertExpense(expenseEntity)

        // 4. Generate context-aware varied notification message
        val recentBodies = dao.getRecentMessageBodies(SpendlyConfig.MESSAGE_HISTORY_SIZE)
        val generatedMessage = SpendlyMessageGenerator.generateMessage(
            calc = calculation,
            recentMessages = recentBodies,
            customIcon = category.icon
        )

        // 5. Persist notification history
        dao.insertMessageHistory(
            MessageHistoryEntity(
                title = generatedMessage.title,
                body = generatedMessage.body,
                categoryName = category.name,
                budgetStatus = generatedMessage.budgetStatus.name,
                createdAt = now
            )
        )

        return ExpenseActionResult.Success(
            calculation = calculation,
            notification = generatedMessage
        )
    }

    suspend fun updateExpense(
        expenseId: String,
        rawAmount: String,
        category: CategoryEntity,
        paymentMethod: PaymentMethod,
        expenseDate: LocalDate,
        description: String,
        merchant: String? = null,
        notes: String? = null
    ): SimpleActionResult {
        val existing = dao.getExpenseById(expenseId)
            ?: return SimpleActionResult.Error("Expense not found.")

        val validation = SpendlyValidators.validateExpenseInput(
            rawAmount = rawAmount,
            categoryName = category.name,
            paymentMethod = paymentMethod.code,
            expenseDate = expenseDate,
            description = description
        )
        if (validation is ValidationResult.Invalid) {
            return SimpleActionResult.Error(validation.message)
        }

        val amount = SpendlyCalculations.toDecimal(rawAmount)
        val month = SpendlyCalculations.getMonthKey(expenseDate)

        dao.updateExpense(
            existing.copy(
                amount = amount.toPlainString(),
                categoryId = category.id,
                categoryName = category.name,
                paymentMethod = paymentMethod.code,
                expenseDate = expenseDate.toString(),
                month = month,
                description = description.trim(),
                merchant = merchant?.trim()?.takeIf { it.isNotEmpty() },
                notes = notes?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = System.currentTimeMillis()
            )
        )
        return SimpleActionResult.Success
    }

    suspend fun deleteExpense(expenseId: String) {
        dao.deleteExpenseById(expenseId)
    }

    suspend fun copyBudgetsFromPreviousMonth(fromMonth: String, toMonth: String): SimpleActionResult {
        val prevMonthly = dao.getMonthlyBudget(fromMonth)
        val prevCategories = dao.getCategoryBudgetsForMonth(fromMonth)
        if (prevMonthly == null && prevCategories.isEmpty()) {
            return SimpleActionResult.Error("No budget found in $fromMonth to copy.")
        }
        val now = System.currentTimeMillis()
        database.withTransaction {
            if (prevMonthly != null) {
                dao.upsertMonthlyBudget(
                    prevMonthly.copy(
                        month = toMonth,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            prevCategories.forEach { catBudget ->
                val existing = dao.getCategoryBudget(catBudget.categoryId, toMonth)
                dao.upsertCategoryBudget(
                    catBudget.copy(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        month = toMonth,
                        createdAt = existing?.createdAt ?: now,
                        updatedAt = now
                    )
                )
            }
        }
        return SimpleActionResult.Success
    }

    /**
     * Ports POST /users/seed from backend/app/routes/users.py:
     * Loads the ₹1,08,000 real-world monthly budget with 15 categories totaling ₹98,500.
     */
    suspend fun seedRealWorldBudget(month: String) {
        val now = System.currentTimeMillis()
        database.withTransaction {
            dao.deleteAllExpenses()
            dao.deleteAllCategoryBudgets()
            dao.deleteAllMonthlyBudgets()
            dao.deleteAllCategories()
            dao.deleteAllMessageHistory()

            dao.upsertMonthlyBudget(
                MonthlyBudgetEntity(
                    month = month,
                    totalIncome = SpendlyConfig.REAL_WORLD_SEED_INCOME.toPlainString(),
                    notes = "Real-world monthly plan",
                    createdAt = now,
                    updatedAt = now
                )
            )

            val categories = mutableListOf<CategoryEntity>()
            val budgets = mutableListOf<CategoryBudgetEntity>()

            SpendlyConfig.REAL_WORLD_SEED_CATEGORIES.forEach { (name, planned, icon) ->
                val catId = UUID.randomUUID().toString()
                categories += CategoryEntity(
                    id = catId,
                    name = name,
                    icon = icon,
                    isCustom = false,
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
                budgets += CategoryBudgetEntity(
                    id = UUID.randomUUID().toString(),
                    categoryId = catId,
                    categoryName = name,
                    month = month,
                    plannedAmount = planned.toPlainString(),
                    createdAt = now,
                    updatedAt = now
                )
            }

            dao.upsertCategories(categories)
            dao.upsertCategoryBudgets(budgets)
        }
    }

    /**
     * Ports POST /users/reset from backend/app/routes/users.py:
     * Clears all data and restores default categories.
     */
    suspend fun resetAllData() {
        database.withTransaction {
            dao.deleteAllExpenses()
            dao.deleteAllCategoryBudgets()
            dao.deleteAllMonthlyBudgets()
            dao.deleteAllCategories()
            dao.deleteAllMessageHistory()
        }
        ensureDefaultCategories()
    }
}
