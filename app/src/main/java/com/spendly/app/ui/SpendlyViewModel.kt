package com.spendly.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.spendly.app.data.local.CategoryBudgetEntity
import com.spendly.app.data.local.CategoryEntity
import com.spendly.app.data.local.ExpenseEntity
import com.spendly.app.data.local.MessageHistoryEntity
import com.spendly.app.data.local.MonthlyBudgetEntity
import com.spendly.app.data.repository.ExpenseActionResult
import com.spendly.app.data.repository.SimpleActionResult
import com.spendly.app.data.repository.SpendlyRepository
import com.spendly.app.domain.CategorySummary
import com.spendly.app.domain.DashboardTotals
import com.spendly.app.domain.GeneratedNotificationMessage
import com.spendly.app.domain.PaymentMethod
import com.spendly.app.domain.PaymentMethodTotals
import com.spendly.app.domain.SpendlyCalculations
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedMonthKey: String = YearMonth.now().format(DateTimeFormatter.ofPattern("yyyy-MM")),
    val selectedMonthLabel: String = YearMonth.now().format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
    val categories: List<CategoryEntity> = emptyList(),
    val monthlyBudget: MonthlyBudgetEntity? = null,
    val categoryBudgets: List<CategoryBudgetEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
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
    val messageHistory: List<MessageHistoryEntity> = emptyList(),
    val monthlyOverviews: List<MonthlyOverviewItem> = emptyList(),
    val filterCategoryId: String? = null,
    val filterPaymentMethod: PaymentMethod? = null,
    val searchQuery: String = "",
    val isSaving: Boolean = false
) {
    val filteredExpenses: List<ExpenseEntity>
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
}

private data class MonthDataBundle(
    val month: YearMonth,
    val categories: List<CategoryEntity>,
    val monthlyBudget: MonthlyBudgetEntity?,
    val categoryBudgets: List<CategoryBudgetEntity>,
    val expenses: List<ExpenseEntity>
)

private data class FilterState(
    val categoryId: String? = null,
    val paymentMethod: PaymentMethod? = null,
    val searchQuery: String = ""
)

@OptIn(ExperimentalCoroutinesApi::class)
class SpendlyViewModel(private val repository: SpendlyRepository) : ViewModel() {

    private val monthKeyFormatter = DateTimeFormatter.ofPattern("yyyy-MM")
    private val monthDisplayFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _filterState = MutableStateFlow(FilterState())
    private val _isSaving = MutableStateFlow(false)

    private val _activeNotification = MutableStateFlow<GeneratedNotificationMessage?>(null)
    val activeNotification: StateFlow<GeneratedNotificationMessage?> = _activeNotification.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategories()
        }
    }

    private val monthBundleFlow = _selectedMonth.flatMapLatest { month ->
        val monthKey = month.format(monthKeyFormatter)
        combine(
            repository.observeActiveCategories(),
            repository.observeMonthlyBudget(monthKey),
            repository.observeCategoryBudgetsForMonth(monthKey),
            repository.observeExpensesForMonth(monthKey)
        ) { categories, monthlyBudget, categoryBudgets, expenses ->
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
        repository.observeAllMonthlyBudgets(),
        repository.observeAllExpenses()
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

    val uiState: StateFlow<SpendlyUiState> = combine(
        monthBundleFlow,
        repository.observeMessageHistory(),
        allMonthsOverviewFlow,
        _filterState,
        _isSaving
    ) { bundle, history, overviews, filter, saving ->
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

        SpendlyUiState(
            selectedMonth = bundle.month,
            selectedMonthKey = bundle.month.format(monthKeyFormatter),
            selectedMonthLabel = bundle.month.format(monthDisplayFormatter),
            categories = bundle.categories,
            monthlyBudget = bundle.monthlyBudget,
            categoryBudgets = bundle.categoryBudgets,
            expenses = bundle.expenses,
            dashboardTotals = dashboardTotals,
            categorySummaries = summaries,
            paymentTotals = paymentTotals,
            messageHistory = history,
            monthlyOverviews = overviews,
            filterCategoryId = filter.categoryId,
            filterPaymentMethod = filter.paymentMethod,
            searchQuery = filter.searchQuery,
            isSaving = saving
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SpendlyUiState()
    )

    fun selectPreviousMonth() {
        _selectedMonth.update { it.minusMonths(1) }
    }

    fun selectNextMonth() {
        _selectedMonth.update { it.plusMonths(1) }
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

    fun addExpense(
        rawAmount: String,
        category: CategoryEntity,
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
                        showNotificationBanner(result.notification)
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

    fun updateExpense(
        expenseId: String,
        rawAmount: String,
        category: CategoryEntity,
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
                        _snackbarMessage.value = "Expense updated and totals recalculated."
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
            repository.deleteExpense(expenseId)
            _snackbarMessage.value = "Expense deleted and totals updated."
        }
    }

    fun saveMonthlyBudget(rawIncome: String, notes: String?, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val monthKey = _selectedMonth.value.format(monthKeyFormatter)
            when (val res = repository.setMonthlyBudget(monthKey, rawIncome, notes)) {
                SimpleActionResult.Success -> {
                    onResult(null)
                    _snackbarMessage.value = "Monthly budget saved."
                }
                is SimpleActionResult.Error -> onResult(res.message)
            }
        }
    }

    fun saveCategoryBudget(category: CategoryEntity, rawAmount: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val monthKey = _selectedMonth.value.format(monthKeyFormatter)
            when (val res = repository.setCategoryBudget(category, monthKey, rawAmount)) {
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
            when (val res = repository.createCategory(name, icon, monthKey, rawPlanned)) {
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
            repository.deleteCategory(categoryId)
            if (_filterState.value.categoryId == categoryId) {
                _filterState.update { it.copy(categoryId = null) }
            }
            _snackbarMessage.value = "Category '$categoryName' removed."
        }
    }

    fun copyFromPreviousMonth() {
        viewModelScope.launch {
            val current = _selectedMonth.value
            val prevKey = current.minusMonths(1).format(monthKeyFormatter)
            val currKey = current.format(monthKeyFormatter)
            when (val res = repository.copyBudgetsFromPreviousMonth(prevKey, currKey)) {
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
            repository.seedRealWorldBudget(monthKey)
            _filterState.value = FilterState()
            _snackbarMessage.value = "Loaded ₹1,08,000 demo budget with 15 categories."
        }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            _filterState.value = FilterState()
            _activeNotification.value = null
            _snackbarMessage.value = "All data reset. Default categories restored."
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

    class Factory(private val repository: SpendlyRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SpendlyViewModel(repository) as T
        }
    }
}
