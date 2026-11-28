package com.spendly.app.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.spendly.app.data.auth.AuthPreferences
import com.spendly.app.data.remote.CategoryBudgetDoc
import com.spendly.app.data.remote.CategoryDoc
import com.spendly.app.data.remote.ExpenseDoc
import com.spendly.app.data.remote.MessageHistoryDoc
import com.spendly.app.data.remote.MonthlyBudgetDoc
import com.spendly.app.data.remote.SavingsGoalDoc
import com.spendly.app.data.remote.ThemeModePreference
import com.spendly.app.data.remote.UserProfileDoc
import com.spendly.app.data.repository.ExpenseActionResult
import com.spendly.app.data.repository.SimpleActionResult
import com.spendly.app.data.repository.SpendlyRepository
import com.spendly.app.domain.BudgetStatus
import com.spendly.app.domain.CategorySummary
import com.spendly.app.domain.DashboardTotals
import com.spendly.app.domain.GeneratedNotificationMessage
import com.spendly.app.domain.PaymentMethod
import com.spendly.app.domain.PaymentMethodTotals
import com.spendly.app.domain.SpendlyCalculations
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class MonthlyOverviewItem(
    val month: String,
    val displayLabel: String,
    val totalIncome: BigDecimal,
    val totalSpent: BigDecimal,
    val remaining: BigDecimal,
    val expenseCount: Int
)

data class SpendlyUiState(
    val userId: String = "",
    val userProfile: UserProfileDoc? = null,
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedMonthKey: String = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM")),
    val selectedMonthLabel: String = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
    val availableYears: List<Int> = defaultYearRange(),
    val categories: List<CategoryDoc> = emptyList(),
    val monthlyBudget: MonthlyBudgetDoc? = null,
    val categoryBudgets: List<CategoryBudgetDoc> = emptyList(),
    val expenses: List<ExpenseDoc> = emptyList(),
    val savingsGoals: List<SavingsGoalDoc> = emptyList(),
    val dashboardTotals: DashboardTotals = SpendlyCalculations.calculateDashboardTotals(
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO
    ),
    val categorySummaries: List<CategorySummary> = emptyList(),
    val paymentTotals: PaymentMethodTotals = PaymentMethodTotals(
        BigDecimal.ZERO,
        BigDecimal.ZERO,
        BigDecimal.ZERO
    ),
    val messageHistory: List<MessageHistoryDoc> = emptyList(),
    val monthlyOverviews: List<MonthlyOverviewItem> = emptyList(),
    val filterCategoryId: String? = null,
    val filterPaymentMethod: PaymentMethod? = null,
    val searchQuery: String = "",
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    val selectedMonthNumber: Int get() = selectedMonth.monthValue
    val selectedYear: Int get() = selectedMonth.year

    val themeMode: ThemeModePreference
        get() = userProfile?.resolvedThemeMode ?: ThemeModePreference.SYSTEM

    val filteredExpenses: List<ExpenseDoc>
        get() = expenses.filter { exp ->
            val matchesCategory = filterCategoryId == null || exp.categoryId == filterCategoryId
            val matchesMethod = filterPaymentMethod == null ||
                exp.paymentMethod.equals(filterPaymentMethod.code, ignoreCase = true)
            val q = searchQuery.trim()
            val matchesQuery = q.isEmpty() ||
                exp.description.contains(q, ignoreCase = true) ||
                exp.categoryName.contains(q, ignoreCase = true) ||
                (exp.merchant?.contains(q, ignoreCase = true) == true)
            matchesCategory && matchesMethod && matchesQuery
        }

    val categoryBudgetMap: Map<String, BigDecimal>
        get() = categoryBudgets.associate { it.categoryId to SpendlyCalculations.toDecimal(it.plannedAmount) }

    val totalSavingsTarget: BigDecimal
        get() = savingsGoals.fold(BigDecimal.ZERO.setScale(2)) { acc, goal ->
            acc + SpendlyCalculations.toDecimal(goal.targetAmount)
        }

    val totalSavingsSaved: BigDecimal
        get() = savingsGoals.fold(BigDecimal.ZERO.setScale(2)) { acc, goal ->
            acc + SpendlyCalculations.toDecimal(goal.savedAmount)
        }

    val monthlyNetSavings: BigDecimal
        get() = dashboardTotals.actualRemaining

    val monthlySavingsRatePercent: Double
        get() = if (dashboardTotals.totalIncome <= BigDecimal.ZERO) {
            0.0
        } else {
            SpendlyCalculations.calculateRemainingPercentage(
                remainingBalance = dashboardTotals.actualRemaining,
                categoryBudget = dashboardTotals.totalIncome
            )
        }
}

private fun defaultYearRange(): List<Int> {
    val currentYear = YearMonth.now().year
    return ((currentYear - 4)..(currentYear + 1)).toList().sortedDescending()
}

private data class MonthDataBundle(
    val month: YearMonth,
    val categories: List<CategoryDoc>,
    val monthlyBudget: MonthlyBudgetDoc?,
    val categoryBudgets: List<CategoryBudgetDoc>,
    val expenses: List<ExpenseDoc>
)

private data class AccountBundle(
    val profile: UserProfileDoc?,
    val savingsGoals: List<SavingsGoalDoc>,
    val messageHistory: List<MessageHistoryDoc>,
    val monthlyOverviews: List<MonthlyOverviewItem>
)

private data class FilterState(
    val categoryId: String? = null,
    val paymentMethod: PaymentMethod? = null,
    val searchQuery: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class SpendlyViewModel(
    private val repository: SpendlyRepository,
    private val userId: String,
    initialDisplayName: String?,
    initialEmail: String?
) : ViewModel() {

    private val monthKeyFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
    private val monthDisplayFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _filterState = MutableStateFlow(FilterState())
    private val _isSaving = MutableStateFlow(false)
    private val _streamError = MutableStateFlow<String?>(null)
    private val _hasLoadedOnce = MutableStateFlow(false)

    private val _activeNotification = MutableStateFlow<GeneratedNotificationMessage?>(null)
    val activeNotification: StateFlow<GeneratedNotificationMessage?> = _activeNotification.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val result = repository.ensureUserInitialized(
                userId = userId,
                displayName = initialDisplayName,
                email = initialEmail
            )
            result.onFailure { err ->
                _streamError.value = err.localizedMessage ?: "Unable to initialize Spendly account."
            }
            _hasLoadedOnce.value = true
        }
    }

    private fun <T> Flow<T>.guardStream(fallback: T): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        _streamError.value = firestoreError?.localizedMessage
            ?: error.localizedMessage
            ?: "Unable to sync your Spendly data."
        emit(fallback)
    }

    private val monthBundleFlow = _selectedMonth.flatMapLatest { month ->
        val monthKey = month.format(monthKeyFormatter)
        combine(
            repository.observeActiveCategories(userId).guardStream(emptyList()),
            repository.observeMonthlyBudget(userId, monthKey).guardStream(null),
            repository.observeCategoryBudgetsForMonth(userId, monthKey).guardStream(emptyList()),
            repository.observeExpensesForMonth(userId, monthKey).guardStream(emptyList())
        ) { categories, monthlyBudget, categoryBudgets, expenses ->
            _hasLoadedOnce.value = true
            MonthDataBundle(
                month = month,
                categories = categories,
                monthlyBudget = monthlyBudget,
                categoryBudgets = categoryBudgets,
                expenses = expenses
            )
        }
    }

    private val allMonthsOverviewFlow = combine(
        repository.observeAllMonthlyBudgets(userId).guardStream(emptyList()),
        repository.observeAllExpenses(userId).guardStream(emptyList())
    ) { allBudgets, allExpenses ->
        val budgetByMonth = allBudgets.associateBy { it.month }
        val expensesByMonth = allExpenses.groupBy { it.month }
        val allMonthKeys = (budgetByMonth.keys + expensesByMonth.keys).sortedDescending()
        allMonthKeys.map { monthKey ->
            val income = budgetByMonth[monthKey]?.let { SpendlyCalculations.toDecimal(it.totalIncome) }
                ?: BigDecimal.ZERO.setScale(2)
            val monthExpenses = expensesByMonth[monthKey].orEmpty()
            val spent = monthExpenses.fold(BigDecimal.ZERO.setScale(2)) { acc, item ->
                acc + SpendlyCalculations.toDecimal(item.amount)
            }
            val displayLabel = runCatching {
                YearMonth.parse(monthKey, monthKeyFormatter).format(monthDisplayFormatter)
            }.getOrDefault(monthKey)
            MonthlyOverviewItem(
                month = monthKey,
                displayLabel = displayLabel,
                totalIncome = income,
                totalSpent = spent,
                remaining = SpendlyCalculations.toDecimal(income - spent),
                expenseCount = monthExpenses.size
            )
        }
    }

    private val accountBundleFlow = combine(
        repository.observeUserProfile(userId).guardStream(null),
        repository.observeSavingsGoals(userId).guardStream(emptyList()),
        repository.observeMessageHistory(userId).guardStream(emptyList()),
        allMonthsOverviewFlow
    ) { profile, goals, history, overviews ->
        AccountBundle(
            profile = profile,
            savingsGoals = goals,
            messageHistory = history,
            monthlyOverviews = overviews
        )
    }

    val uiState: StateFlow<SpendlyUiState> = combine(
        monthBundleFlow,
        accountBundleFlow,
        _filterState,
        _isSaving,
        combine(_hasLoadedOnce, _streamError) { loaded, err -> loaded to err }
    ) { bundle, account, filter, saving, (loaded, streamErr) ->
        val totalIncome = bundle.monthlyBudget?.let { SpendlyCalculations.toDecimal(it.totalIncome) }
            ?: BigDecimal.ZERO.setScale(2)
        val totalPlanned = bundle.categoryBudgets.fold(BigDecimal.ZERO.setScale(2)) { acc, b ->
            acc + SpendlyCalculations.toDecimal(b.plannedAmount)
        }
        val totalActual = bundle.expenses.fold(BigDecimal.ZERO.setScale(2)) { acc, e ->
            acc + SpendlyCalculations.toDecimal(e.amount)
        }

        val dashboardTotals = SpendlyCalculations.calculateDashboardTotals(
            totalIncome = totalIncome,
            totalPlanned = totalPlanned,
            totalActualSpending = totalActual
        )

        val paymentTotals = SpendlyCalculations.calculatePaymentMethodTotals(
            bundle.expenses.map { it.paymentMethod to SpendlyCalculations.toDecimal(it.amount) }
        )

        val budgetByCatId = bundle.categoryBudgets.associateBy { it.categoryId }
        val expensesByCatId = bundle.expenses.groupBy { it.categoryId }

        val summaries = bundle.categories.mapNotNull { cat ->
            val planned = budgetByCatId[cat.id]?.let { SpendlyCalculations.toDecimal(it.plannedAmount) }
                ?: BigDecimal.ZERO.setScale(2)
            val catExpenses = expensesByCatId[cat.id].orEmpty()
            val spent = catExpenses.fold(BigDecimal.ZERO.setScale(2)) { acc, e ->
                acc + SpendlyCalculations.toDecimal(e.amount)
            }
            if (planned > BigDecimal.ZERO || catExpenses.isNotEmpty()) {
                SpendlyCalculations.calculateCategorySummary(
                    categoryId = cat.id,
                    categoryName = cat.name,
                    plannedAmount = planned,
                    actualSpending = spent,
                    expenseCount = catExpenses.size,
                    icon = cat.icon
                )
            } else {
                null
            }
        }.sortedByDescending { it.actualSpending }

        val dataYears = account.monthlyOverviews
            .mapNotNull { it.month.substringBefore("-").toIntOrNull() }
        val mergedYears = (defaultYearRange() + dataYears + bundle.month.year)
            .distinct()
            .sortedDescending()

        SpendlyUiState(
            userId = userId,
            userProfile = account.profile,
            selectedMonth = bundle.month,
            selectedMonthKey = bundle.month.format(monthKeyFormatter),
            selectedMonthLabel = bundle.month.format(monthDisplayFormatter),
            availableYears = mergedYears,
            categories = bundle.categories,
            monthlyBudget = bundle.monthlyBudget,
            categoryBudgets = bundle.categoryBudgets,
            expenses = bundle.expenses,
            savingsGoals = account.savingsGoals,
            dashboardTotals = dashboardTotals,
            categorySummaries = summaries,
            paymentTotals = paymentTotals,
            messageHistory = account.messageHistory,
            monthlyOverviews = account.monthlyOverviews,
            filterCategoryId = filter.categoryId,
            filterPaymentMethod = filter.paymentMethod,
            searchQuery = filter.searchQuery,
            isLoading = !loaded,
            isSaving = saving,
            errorMessage = streamErr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SpendlyUiState(userId = userId)
    )

    fun selectMonthNumber(monthNumber: Int) {
        if (monthNumber !in 1..12) return
        _selectedMonth.update { current -> YearMonth.of(current.year, monthNumber) }
    }

    fun selectYear(year: Int) {
        if (year !in 2000..2100) return
        _selectedMonth.update { current -> YearMonth.of(year, current.monthValue) }
    }

    fun selectMonth(monthKey: String) {
        runCatching { YearMonth.parse(monthKey, monthKeyFormatter) }
            .onSuccess { _selectedMonth.value = it }
    }

    fun setCategoryFilter(categoryId: String?) {
        _filterState.update { it.copy(categoryId = categoryId) }
    }

    fun setPaymentMethodFilter(method: PaymentMethod?) {
        _filterState.update { it.copy(paymentMethod = method) }
    }

    fun setSearchQuery(query: String) {
        _filterState.update { it.copy(searchQuery = query) }
    }

    fun clearFilters() {
        _filterState.value = FilterState()
    }

    fun dismissNotification() {
        _activeNotification.value = null
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun clearErrorMessage() {
        _streamError.value = null
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun updateProfile(
        fullName: String,
        avatarEmoji: String,
        onResult: (String?) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (val res = repository.updateUserProfile(userId, fullName, avatarEmoji)) {
                    SimpleActionResult.Success -> {
                        onResult(null)
                        _snackbarMessage.value = "Profile updated and synced."
                    }
                    is SimpleActionResult.Error -> onResult(res.message)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun updateSettings(
        context: Context? = null,
        themeMode: ThemeModePreference? = null,
        expenseAlertsEnabled: Boolean? = null,
        budgetCautionAlertsEnabled: Boolean? = null,
        overBudgetAlertsEnabled: Boolean? = null,
        friendlyToneEnabled: Boolean? = null,
        rememberMeEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            if (rememberMeEnabled != null && context != null) {
                AuthPreferences.setRememberMeEnabled(context, rememberMeEnabled)
            }
            when (
                val res = repository.updateUserSettings(
                    userId = userId,
                    themeMode = themeMode,
                    expenseAlertsEnabled = expenseAlertsEnabled,
                    budgetCautionAlertsEnabled = budgetCautionAlertsEnabled,
                    overBudgetAlertsEnabled = overBudgetAlertsEnabled,
                    friendlyToneEnabled = friendlyToneEnabled,
                    rememberMeEnabled = rememberMeEnabled
                )
            ) {
                SimpleActionResult.Success -> {
                    _snackbarMessage.value = "Preferences saved."
                }
                is SimpleActionResult.Error -> {
                    _snackbarMessage.value = res.message
                }
            }
        }
    }

    fun addExpense(
        rawAmount: String,
        category: CategoryDoc,
        paymentMethod: PaymentMethod,
        expenseDate: LocalDate,
        description: String,
        merchant: String?,
        notes: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (
                    val result = repository.createExpense(
                        userId = userId,
                        rawAmount = rawAmount,
                        category = category,
                        paymentMethod = paymentMethod,
                        expenseDate = expenseDate,
                        description = description,
                        merchant = merchant,
                        notes = notes
                    )
                ) {
                    is ExpenseActionResult.Success -> {
                        val expenseMonth = YearMonth.from(expenseDate)
                        if (expenseMonth != _selectedMonth.value) {
                            _selectedMonth.value = expenseMonth
                        }
                        onSuccess()
                        if (shouldDisplayBanner(result.notification.budgetStatus)) {
                            showNotificationBanner(result.notification)
                        }
                    }
                    is ExpenseActionResult.Error -> {
                        onError(result.message)
                    }
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    private fun shouldDisplayBanner(status: BudgetStatus): Boolean {
        val profile = uiState.value.userProfile ?: return true
        if (!profile.expenseAlertsEnabled) return false
        return when (status) {
            BudgetStatus.CAUTION, BudgetStatus.LOW -> profile.budgetCautionAlertsEnabled
            BudgetStatus.EXCEEDED -> profile.overBudgetAlertsEnabled
            BudgetStatus.HEALTHY, BudgetStatus.POSITIVE -> true
        }
    }

    fun updateExpense(
        expenseId: String,
        rawAmount: String,
        category: CategoryDoc,
        paymentMethod: PaymentMethod,
        expenseDate: LocalDate,
        description: String,
        merchant: String?,
        notes: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (
                    val result = repository.updateExpense(
                        userId = userId,
                        expenseId = expenseId,
                        rawAmount = rawAmount,
                        category = category,
                        paymentMethod = paymentMethod,
                        expenseDate = expenseDate,
                        description = description,
                        merchant = merchant,
                        notes = notes
                    )
                ) {
                    SimpleActionResult.Success -> {
                        onSuccess()
                        _snackbarMessage.value = "Transaction updated and totals recalculated."
                    }
                    is SimpleActionResult.Error -> onError(result.message)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            when (val res = repository.deleteExpense(userId, expenseId)) {
                SimpleActionResult.Success -> _snackbarMessage.value = "Transaction deleted and totals updated."
                is SimpleActionResult.Error -> _snackbarMessage.value = res.message
            }
        }
    }

    fun saveMonthlyBudget(rawIncome: String, notes: String?, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val monthKey = _selectedMonth.value.format(monthKeyFormatter)
            when (val res = repository.setMonthlyBudget(userId, monthKey, rawIncome, notes)) {
                SimpleActionResult.Success -> {
                    onResult(null)
                    _snackbarMessage.value = "Monthly income saved."
                }
                is SimpleActionResult.Error -> onResult(res.message)
            }
        }
    }

    fun saveCategoryBudget(category: CategoryDoc, rawAmount: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val monthKey = _selectedMonth.value.format(monthKeyFormatter)
            when (val res = repository.setCategoryBudget(userId, category, monthKey, rawAmount)) {
                SimpleActionResult.Success -> {
                    onResult(null)
                    _snackbarMessage.value = "${category.name} budget updated."
                }
                is SimpleActionResult.Error -> onResult(res.message)
            }
        }
    }

    fun createCategory(name: String, icon: String, rawPlanned: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val monthKey = _selectedMonth.value.format(monthKeyFormatter)
            when (val res = repository.createCategory(userId, name, icon, monthKey, rawPlanned)) {
                SimpleActionResult.Success -> {
                    onResult(null)
                    _snackbarMessage.value = "Category '$name' created."
                }
                is SimpleActionResult.Error -> onResult(res.message)
            }
        }
    }

    fun deleteCategory(categoryId: String, categoryName: String) {
        viewModelScope.launch {
            when (val res = repository.deleteCategory(userId, categoryId)) {
                SimpleActionResult.Success -> {
                    if (_filterState.value.categoryId == categoryId) {
                        _filterState.update { it.copy(categoryId = null) }
                    }
                    _snackbarMessage.value = "Category '$categoryName' removed."
                }
                is SimpleActionResult.Error -> _snackbarMessage.value = res.message
            }
        }
    }

    fun saveSavingsGoal(
        goalId: String?,
        name: String,
        icon: String,
        rawTargetAmount: String,
        rawSavedAmount: String,
        targetMonth: String?,
        notes: String?,
        onResult: (String?) -> Unit
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (
                    val res = repository.saveSavingsGoal(
                        userId = userId,
                        goalId = goalId,
                        name = name,
                        icon = icon,
                        rawTargetAmount = rawTargetAmount,
                        rawSavedAmount = rawSavedAmount,
                        targetMonth = targetMonth,
                        notes = notes
                    )
                ) {
                    SimpleActionResult.Success -> {
                        onResult(null)
                        _snackbarMessage.value = if (goalId == null) "Savings goal created." else "Savings goal updated."
                    }
                    is SimpleActionResult.Error -> onResult(res.message)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun addSavingsContribution(goal: SavingsGoalDoc, rawContribution: String, onResult: (String?) -> Unit) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                when (val res = repository.addSavingsContribution(userId, goal, rawContribution)) {
                    SimpleActionResult.Success -> {
                        onResult(null)
                        _snackbarMessage.value = "Added savings to ${goal.name}."
                    }
                    is SimpleActionResult.Error -> onResult(res.message)
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteSavingsGoal(goalId: String, goalName: String) {
        viewModelScope.launch {
            when (val res = repository.deleteSavingsGoal(userId, goalId)) {
                SimpleActionResult.Success -> _snackbarMessage.value = "Removed savings goal '$goalName'."
                is SimpleActionResult.Error -> _snackbarMessage.value = res.message
            }
        }
    }

    fun copyFromPreviousMonth() {
        viewModelScope.launch {
            val current = _selectedMonth.value
            val prevKey = current.minusMonths(1).format(monthKeyFormatter)
            val currKey = current.format(monthKeyFormatter)
            when (val res = repository.copyBudgetsFromPreviousMonth(userId, prevKey, currKey)) {
                SimpleActionResult.Success -> {
                    _snackbarMessage.value = "Copied budgets from previous month."
                }
                is SimpleActionResult.Error -> {
                    _snackbarMessage.value = res.message
                }
            }
        }
    }

    fun loadRealWorldDemoBudget() {
        viewModelScope.launch {
            val monthKey = _selectedMonth.value.format(monthKeyFormatter)
            when (val res = repository.seedRealWorldBudget(userId, monthKey)) {
                SimpleActionResult.Success -> {
                    _filterState.value = FilterState()
                    _snackbarMessage.value = "Loaded ₹1,08,000 demo budget with 15 categories."
                }
                is SimpleActionResult.Error -> {
                    _snackbarMessage.value = res.message
                }
            }
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            when (val res = repository.resetAllFinancialData(userId)) {
                SimpleActionResult.Success -> {
                    _filterState.value = FilterState()
                    _activeNotification.value = null
                    _snackbarMessage.value = "Financial data reset. Default categories restored."
                }
                is SimpleActionResult.Error -> {
                    _snackbarMessage.value = res.message
                }
            }
        }
    }

    fun deleteAllUserCloudData(onComplete: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val res = repository.deleteAllUserDataForAccountDeletion(userId)
                onComplete(res)
            } finally {
                _isSaving.value = false
            }
        }
    }

    private fun showNotificationBanner(message: GeneratedNotificationMessage) {
        _activeNotification.value = message
        viewModelScope.launch {
            delay(6_500)
            if (_activeNotification.value == message) {
                _activeNotification.value = null
            }
        }
    }

    class Factory(
        private val repository: SpendlyRepository,
        private val userId: String,
        private val initialDisplayName: String?,
        private val initialEmail: String?
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SpendlyViewModel(
                repository = repository,
                userId = userId,
                initialDisplayName = initialDisplayName,
                initialEmail = initialEmail
            ) as T
        }
    }
}
