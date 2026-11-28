package com.spendly.app.data.repository

import android.content.Context
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.spendly.app.R
import com.spendly.app.data.remote.CategoryBudgetDoc
import com.spendly.app.data.remote.CategoryDoc
import com.spendly.app.data.remote.ExpenseDoc
import com.spendly.app.data.remote.MessageHistoryDoc
import com.spendly.app.data.remote.MonthlyBudgetDoc
import com.spendly.app.data.remote.OperationType
import com.spendly.app.data.remote.SavingsGoalDoc
import com.spendly.app.data.remote.ThemeModePreference
import com.spendly.app.data.remote.UserProfileDoc
import com.spendly.app.data.remote.handleFirestoreError
import com.spendly.app.domain.ExpenseCalculationResult
import com.spendly.app.domain.GeneratedNotificationMessage
import com.spendly.app.domain.PaymentMethod
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.domain.SpendlyMessageGenerator
import com.spendly.app.domain.SpendlyValidators
import com.spendly.app.domain.ValidationResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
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

class SpendlyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Spendly data.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun categoriesCol(uid: String) = userDoc(uid).collection("categories")
    private fun monthlyBudgetsCol(uid: String) = userDoc(uid).collection("monthly_budgets")
    private fun categoryBudgetsCol(uid: String) = userDoc(uid).collection("category_budgets")
    private fun expensesCol(uid: String) = userDoc(uid).collection("expenses")
    private fun savingsGoalsCol(uid: String) = userDoc(uid).collection("savings_goals")
    private fun messageHistoryCol(uid: String) = userDoc(uid).collection("message_history")

    private fun <T> Flow<T>.logFirestoreStreamError(
        uid: String,
        operationType: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    fun observeUserProfile(userId: String): Flow<UserProfileDoc?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfileDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .logFirestoreStreamError(uid, OperationType.GET, path)
        )
    }

    fun observeActiveCategories(userId: String): Flow<List<CategoryDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/categories"
        emitAll(
            categoriesCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).filter { it.active }
                        .sortedWith(compareBy<CategoryDoc> { it.custom }.thenBy { it.name.lowercase() })
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeMonthlyBudget(userId: String, month: String): Flow<MonthlyBudgetDoc?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/monthly_budgets/$month"
        emitAll(
            monthlyBudgetsCol(uid).document(month)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            MonthlyBudgetDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .logFirestoreStreamError(uid, OperationType.GET, path)
        )
    }

    fun observeAllMonthlyBudgets(userId: String): Flow<List<MonthlyBudgetDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/monthly_budgets"
        emitAll(
            monthlyBudgetsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MonthlyBudgetDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.month }
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeCategoryBudgetsForMonth(userId: String, month: String): Flow<List<CategoryBudgetDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/category_budgets"
        emitAll(
            categoryBudgetsCol(uid)
                .whereEqualTo("month", month)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CategoryBudgetDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeExpensesForMonth(userId: String, month: String): Flow<List<ExpenseDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/expenses"
        emitAll(
            expensesCol(uid)
                .whereEqualTo("month", month)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ExpenseDoc> { it.expenseDate }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeAllExpenses(userId: String): Flow<List<ExpenseDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/expenses"
        emitAll(
            expensesCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExpenseDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ExpenseDoc> { it.expenseDate }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeSavingsGoals(userId: String): Flow<List<SavingsGoalDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/savings_goals"
        emitAll(
            savingsGoalsCol(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavingsGoalDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    fun observeMessageHistory(userId: String): Flow<List<MessageHistoryDoc>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/message_history"
        emitAll(
            messageHistoryCol(uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MessageHistoryDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .logFirestoreStreamError(uid, OperationType.LIST, path)
        )
    }

    suspend fun ensureUserInitialized(
        userId: String,
        displayName: String?,
        email: String?,
        rememberMeDefault: Boolean = true
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val profileSnap = userDoc(uid).get().await()
            if (!profileSnap.exists()) {
                val safeName = displayName?.trim()?.take(80)?.ifEmpty { null }
                    ?: email?.substringBefore("@")?.take(80)?.ifEmpty { null }
                    ?: "Spendly Member"
                val safeEmail = (email ?: "").trim().take(120)
                val payload = mapOf(
                    "userId" to uid,
                    "fullName" to safeName,
                    "email" to safeEmail,
                    "avatarEmoji" to "🌿",
                    "themeMode" to ThemeModePreference.SYSTEM.name,
                    "expenseAlertsEnabled" to true,
                    "budgetCautionAlertsEnabled" to true,
                    "overBudgetAlertsEnabled" to true,
                    "friendlyToneEnabled" to true,
                    "rememberMeEnabled" to rememberMeDefault,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc(uid).set(payload).await()
            }

            val existingCategories = categoriesCol(uid).limit(1).get().await()
            if (existingCategories.isEmpty) {
                val batch = db.batch()
                SpendlyConfig.DEFAULT_CATEGORIES.forEach { (name, icon) ->
                    val docRef = categoriesCol(uid).document(UUID.randomUUID().toString())
                    batch.set(
                        docRef,
                        mapOf(
                            "name" to name,
                            "icon" to icon,
                            "custom" to false,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserProfile(
        userId: String,
        fullName: String,
        avatarEmoji: String
    ): SimpleActionResult {
        when (val check = SpendlyValidators.validateFullName(fullName)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(check.message)
            ValidationResult.Valid -> Unit
        }
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val resolvedEmoji = avatarEmoji.trim().take(16).ifEmpty { "🌿" }
            userDoc(uid).update(
                mapOf(
                    "fullName" to fullName.trim(),
                    "avatarEmoji" to resolvedEmoji,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to update profile.")
        }
    }

    suspend fun updateUserSettings(
        userId: String,
        themeMode: ThemeModePreference? = null,
        expenseAlertsEnabled: Boolean? = null,
        budgetCautionAlertsEnabled: Boolean? = null,
        overBudgetAlertsEnabled: Boolean? = null,
        friendlyToneEnabled: Boolean? = null,
        rememberMeEnabled: Boolean? = null
    ): SimpleActionResult {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val updates = buildMap<String, Any> {
                themeMode?.let { put("themeMode", it.name) }
                expenseAlertsEnabled?.let { put("expenseAlertsEnabled", it) }
                budgetCautionAlertsEnabled?.let { put("budgetCautionAlertsEnabled", it) }
                overBudgetAlertsEnabled?.let { put("overBudgetAlertsEnabled", it) }
                friendlyToneEnabled?.let { put("friendlyToneEnabled", it) }
                rememberMeEnabled?.let { put("rememberMeEnabled", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            userDoc(uid).update(updates).await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to save settings.")
        }
    }

    suspend fun setMonthlyBudget(
        userId: String,
        month: String,
        rawIncome: String,
        notes: String?
    ): SimpleActionResult {
        when (val validation = SpendlyValidators.validatePlannedAmount(rawIncome)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(validation.message)
            ValidationResult.Valid -> Unit
        }
        val path = "users/$userId/monthly_budgets/$month"
        return try {
            val uid = requireUserId(userId)
            val income = SpendlyCalculations.toDecimal(rawIncome).toPlainString()
            val docRef = monthlyBudgetsCol(uid).document(month)
            val existing = docRef.get().await()
            val cleanedNotes = notes?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "totalIncome" to income,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanedNotes != null) {
                    updates["notes"] = cleanedNotes
                } else if (existing.contains("notes")) {
                    updates["notes"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any?>(
                    "month" to month,
                    "totalIncome" to income,
                    "notes" to cleanedNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to save monthly budget.")
        }
    }

    suspend fun createCategory(
        userId: String,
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
        val planned = if (rawPlannedAmount.isBlank()) {
            BigDecimal.ZERO.setScale(2)
        } else {
            when (val amountCheck = SpendlyValidators.validatePlannedAmount(rawPlannedAmount)) {
                is ValidationResult.Invalid -> return SimpleActionResult.Error(amountCheck.message)
                ValidationResult.Valid -> SpendlyCalculations.toDecimal(rawPlannedAmount)
            }
        }

        val path = "users/$userId/categories"
        return try {
            val uid = requireUserId(userId)
            val existing = categoriesCol(uid).get().await()
                .toObjects(CategoryDoc::class.java)
            if (existing.any { it.active && it.name.equals(trimmedName, ignoreCase = true) }) {
                return SimpleActionResult.Error("A category named '$trimmedName' already exists.")
            }

            val categoryId = UUID.randomUUID().toString()
            val resolvedIcon = icon.trim().take(16).ifEmpty { SpendlyConfig.emojiForCategory(trimmedName) }
            val batch = db.batch()
            batch.set(
                categoriesCol(uid).document(categoryId),
                mapOf(
                    "name" to trimmedName,
                    "icon" to resolvedIcon,
                    "custom" to true,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (planned > BigDecimal.ZERO) {
                val budgetId = "${month}_${categoryId}"
                batch.set(
                    categoryBudgetsCol(uid).document(budgetId),
                    mapOf(
                        "categoryId" to categoryId,
                        "categoryName" to trimmedName,
                        "month" to month,
                        "plannedAmount" to planned.toPlainString(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to create category.")
        }
    }

    suspend fun setCategoryBudget(
        userId: String,
        category: CategoryDoc,
        month: String,
        rawPlannedAmount: String
    ): SimpleActionResult {
        when (val validation = SpendlyValidators.validatePlannedAmount(rawPlannedAmount)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(validation.message)
            ValidationResult.Valid -> Unit
        }
        val budgetId = "${month}_${category.id}"
        val path = "users/$userId/category_budgets/$budgetId"
        return try {
            val uid = requireUserId(userId)
            val amount = SpendlyCalculations.toDecimal(rawPlannedAmount).toPlainString()
            val docRef = categoryBudgetsCol(uid).document(budgetId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "categoryName" to category.name,
                        "plannedAmount" to amount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "categoryId" to category.id,
                        "categoryName" to category.name,
                        "month" to month,
                        "plannedAmount" to amount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to update category budget.")
        }
    }

    suspend fun deleteCategory(userId: String, categoryId: String): SimpleActionResult {
        val path = "users/$userId/categories/$categoryId"
        return try {
            val uid = requireUserId(userId)
            val relatedBudgets = categoryBudgetsCol(uid)
                .whereEqualTo("categoryId", categoryId)
                .get()
                .await()
            val batch = db.batch()
            relatedBudgets.documents.forEach { batch.delete(it.reference) }
            batch.delete(categoriesCol(uid).document(categoryId))
            batch.commit().await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to delete category.")
        }
    }

    /**
     * Enforces Spendly spec section 20 order:
     * Validate -> Calculate -> Save -> Generate message -> Persist history
     */
    suspend fun createExpense(
        userId: String,
        rawAmount: String,
        category: CategoryDoc,
        paymentMethod: PaymentMethod,
        expenseDate: LocalDate,
        description: String,
        merchant: String? = null,
        notes: String? = null
    ): ExpenseActionResult {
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

        val path = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val amount = SpendlyCalculations.toDecimal(rawAmount)
            val month = SpendlyCalculations.getMonthKey(expenseDate)

            val monthExpensesSnap = expensesCol(uid)
                .whereEqualTo("month", month)
                .get()
                .await()
            val previousSpending = monthExpensesSnap
                .toObjects(ExpenseDoc::class.java)
                .filter { it.categoryId == category.id }
                .fold(BigDecimal.ZERO.setScale(2)) { acc, item ->
                    acc + SpendlyCalculations.toDecimal(item.amount)
                }

            val budgetSnap = categoryBudgetsCol(uid).document("${month}_${category.id}").get().await()
            val categoryBudget = budgetSnap.getString("plannedAmount")
                ?.let { SpendlyCalculations.toDecimal(it) }
                ?: BigDecimal.ZERO.setScale(2)

            val calculation = SpendlyCalculations.calculateExpenseImpact(
                category = category.name,
                categoryBudget = categoryBudget,
                previousSpending = previousSpending,
                newExpense = amount,
                paymentMethod = paymentMethod
            )

            val expenseId = UUID.randomUUID().toString()
            val expensePayload = mapOf<String, Any?>(
                "amount" to calculation.expenseAmount.toPlainString(),
                "categoryId" to category.id,
                "categoryName" to category.name,
                "paymentMethod" to paymentMethod.code,
                "expenseDate" to expenseDate.toString(),
                "month" to month,
                "description" to description.trim().take(160),
                "merchant" to merchant?.trim()?.take(100)?.takeIf { it.isNotEmpty() },
                "notes" to notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            expensesCol(uid).document(expenseId).set(expensePayload).await()

            val recentBodies = runCatching {
                messageHistoryCol(uid)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(SpendlyConfig.MESSAGE_HISTORY_SIZE.toLong())
                    .get()
                    .await()
                    .documents
                    .mapNotNull { it.getString("body") }
            }.getOrDefault(emptyList())

            val generatedMessage = SpendlyMessageGenerator.generateMessage(
                calc = calculation,
                recentMessages = recentBodies,
                customIcon = category.icon
            )

            runCatching {
                val msgId = UUID.randomUUID().toString()
                messageHistoryCol(uid).document(msgId).set(
                    mapOf(
                        "title" to generatedMessage.title.take(120),
                        "body" to generatedMessage.body.take(400),
                        "categoryName" to category.name.take(50),
                        "budgetStatus" to generatedMessage.budgetStatus.name,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            ExpenseActionResult.Success(
                calculation = calculation,
                notification = generatedMessage
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            ExpenseActionResult.Error(e.localizedMessage ?: "Failed to save expense.")
        }
    }

    suspend fun updateExpense(
        userId: String,
        expenseId: String,
        rawAmount: String,
        category: CategoryDoc,
        paymentMethod: PaymentMethod,
        expenseDate: LocalDate,
        description: String,
        merchant: String? = null,
        notes: String? = null
    ): SimpleActionResult {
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

        val path = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            val amount = SpendlyCalculations.toDecimal(rawAmount).toPlainString()
            val month = SpendlyCalculations.getMonthKey(expenseDate)
            val docRef = expensesCol(uid).document(expenseId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                return SimpleActionResult.Error("Expense not found.")
            }

            val cleanedMerchant = merchant?.trim()?.take(100)?.takeIf { it.isNotEmpty() }
            val cleanedNotes = notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val updates = mutableMapOf<String, Any>(
                "amount" to amount,
                "categoryId" to category.id,
                "categoryName" to category.name,
                "paymentMethod" to paymentMethod.code,
                "expenseDate" to expenseDate.toString(),
                "month" to month,
                "description" to description.trim().take(160),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanedMerchant != null) {
                updates["merchant"] = cleanedMerchant
            } else if (existing.contains("merchant")) {
                updates["merchant"] = FieldValue.delete()
            }
            if (cleanedNotes != null) {
                updates["notes"] = cleanedNotes
            } else if (existing.contains("notes")) {
                updates["notes"] = FieldValue.delete()
            }

            docRef.update(updates).await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to update expense.")
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): SimpleActionResult {
        val path = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            expensesCol(uid).document(expenseId).delete().await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to delete expense.")
        }
    }

    suspend fun saveSavingsGoal(
        userId: String,
        goalId: String?,
        name: String,
        icon: String,
        rawTargetAmount: String,
        rawSavedAmount: String,
        targetMonth: String?,
        notes: String?
    ): SimpleActionResult {
        when (val check = SpendlyValidators.validateSavingsGoalInput(name, rawTargetAmount, rawSavedAmount)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(check.message)
            ValidationResult.Valid -> Unit
        }
        val resolvedId = goalId ?: UUID.randomUUID().toString()
        val path = "users/$userId/savings_goals/$resolvedId"
        return try {
            val uid = requireUserId(userId)
            val target = SpendlyCalculations.toDecimal(rawTargetAmount).toPlainString()
            val saved = SpendlyCalculations.toDecimal(rawSavedAmount.ifBlank { "0" }).toPlainString()
            val cleanedIcon = icon.trim().take(16).ifEmpty { "🎯" }
            val cleanedTargetMonth = targetMonth?.trim()?.take(20)?.takeIf { it.isNotEmpty() }
            val cleanedNotes = notes?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val docRef = savingsGoalsCol(uid).document(resolvedId)

            if (goalId != null) {
                val existing = docRef.get().await()
                val updates = mutableMapOf<String, Any>(
                    "name" to name.trim().take(80),
                    "icon" to cleanedIcon,
                    "targetAmount" to target,
                    "savedAmount" to saved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanedTargetMonth != null) updates["targetMonth"] = cleanedTargetMonth
                else if (existing.contains("targetMonth")) updates["targetMonth"] = FieldValue.delete()
                if (cleanedNotes != null) updates["notes"] = cleanedNotes
                else if (existing.contains("notes")) updates["notes"] = FieldValue.delete()
                docRef.update(updates).await()
            } else {
                val payload = mapOf<String, Any?>(
                    "name" to name.trim().take(80),
                    "icon" to cleanedIcon,
                    "targetAmount" to target,
                    "savedAmount" to saved,
                    "targetMonth" to cleanedTargetMonth,
                    "notes" to cleanedNotes,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to save goal.")
        }
    }

    suspend fun addSavingsContribution(
        userId: String,
        goal: SavingsGoalDoc,
        rawContribution: String
    ): SimpleActionResult {
        when (val check = SpendlyValidators.validateAmount(rawContribution)) {
            is ValidationResult.Invalid -> return SimpleActionResult.Error(check.message)
            ValidationResult.Valid -> Unit
        }
        val path = "users/$userId/savings_goals/${goal.id}"
        return try {
            val uid = requireUserId(userId)
            val current = SpendlyCalculations.toDecimal(goal.savedAmount)
            val delta = SpendlyCalculations.toDecimal(rawContribution)
            val updated = SpendlyCalculations.toDecimal(current + delta)
            savingsGoalsCol(uid).document(goal.id).update(
                mapOf(
                    "savedAmount" to updated.toPlainString(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to add contribution.")
        }
    }

    suspend fun deleteSavingsGoal(userId: String, goalId: String): SimpleActionResult {
        val path = "users/$userId/savings_goals/$goalId"
        return try {
            val uid = requireUserId(userId)
            savingsGoalsCol(uid).document(goalId).delete().await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to delete savings goal.")
        }
    }

    suspend fun copyBudgetsFromPreviousMonth(
        userId: String,
        fromMonth: String,
        toMonth: String
    ): SimpleActionResult {
        val path = "users/$userId/monthly_budgets/$toMonth"
        return try {
            val uid = requireUserId(userId)
            val prevMonthly = monthlyBudgetsCol(uid).document(fromMonth).get().await()
                .takeIf { it.exists() }
                ?.toObject(MonthlyBudgetDoc::class.java)
            val prevCategories = categoryBudgetsCol(uid)
                .whereEqualTo("month", fromMonth)
                .get()
                .await()
                .toObjects(CategoryBudgetDoc::class.java)

            if (prevMonthly == null && prevCategories.isEmpty()) {
                return SimpleActionResult.Error("No budget found in $fromMonth to copy.")
            }

            if (prevMonthly != null) {
                setMonthlyBudget(uid, toMonth, prevMonthly.totalIncome, prevMonthly.notes)
            }
            prevCategories.forEach { catBudget ->
                val targetId = "${toMonth}_${catBudget.categoryId}"
                val targetRef = categoryBudgetsCol(uid).document(targetId)
                val existing = targetRef.get().await()
                if (existing.exists()) {
                    targetRef.update(
                        mapOf(
                            "categoryName" to catBudget.categoryName,
                            "plannedAmount" to catBudget.plannedAmount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    targetRef.set(
                        mapOf(
                            "categoryId" to catBudget.categoryId,
                            "categoryName" to catBudget.categoryName,
                            "month" to toMonth,
                            "plannedAmount" to catBudget.plannedAmount,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to copy budgets.")
        }
    }

    suspend fun seedRealWorldBudget(userId: String, month: String): SimpleActionResult {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            clearFinancialSubcollections(uid)

            val batch = db.batch()
            batch.set(
                monthlyBudgetsCol(uid).document(month),
                mapOf(
                    "month" to month,
                    "totalIncome" to SpendlyConfig.REAL_WORLD_SEED_INCOME.toPlainString(),
                    "notes" to "Real-world monthly plan",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            SpendlyConfig.REAL_WORLD_SEED_CATEGORIES.forEach { (name, planned, icon) ->
                val catId = UUID.randomUUID().toString()
                batch.set(
                    categoriesCol(uid).document(catId),
                    mapOf(
                        "name" to name,
                        "icon" to icon,
                        "custom" to false,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    categoryBudgetsCol(uid).document("${month}_${catId}"),
                    mapOf(
                        "categoryId" to catId,
                        "categoryName" to name,
                        "month" to month,
                        "plannedAmount" to planned.toPlainString(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to load demo budget.")
        }
    }

    suspend fun resetAllFinancialData(userId: String): SimpleActionResult {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            clearFinancialSubcollections(uid)
            val batch = db.batch()
            SpendlyConfig.DEFAULT_CATEGORIES.forEach { (name, icon) ->
                batch.set(
                    categoriesCol(uid).document(UUID.randomUUID().toString()),
                    mapOf(
                        "name" to name,
                        "icon" to icon,
                        "custom" to false,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            SimpleActionResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            SimpleActionResult.Error(e.localizedMessage ?: "Failed to reset financial data.")
        }
    }

    suspend fun deleteAllUserDataForAccountDeletion(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            clearFinancialSubcollections(uid)
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun clearFinancialSubcollections(uid: String) {
        val subcollections = listOf(
            expensesCol(uid),
            categoryBudgetsCol(uid),
            monthlyBudgetsCol(uid),
            categoriesCol(uid),
            savingsGoalsCol(uid),
            messageHistoryCol(uid)
        )
        for (col in subcollections) {
            val docs = col.get().await().documents
            docs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }
    }
}
