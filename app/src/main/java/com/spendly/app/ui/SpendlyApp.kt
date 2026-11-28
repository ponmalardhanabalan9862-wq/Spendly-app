package com.spendly.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.spendly.app.R
import com.spendly.app.data.local.ExpenseEntity
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.ui.components.AddEditExpenseSheet
import com.spendly.app.ui.components.FriendlyNotificationBanner
import com.spendly.app.ui.screens.BudgetSetupScreen
import com.spendly.app.ui.screens.DashboardScreen
import com.spendly.app.ui.screens.ExpensesScreen
import com.spendly.app.ui.screens.UpdatesScreen
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth

@Serializable
data object DashboardRoute

@Serializable
data object ExpensesRoute

@Serializable
data object BudgetsRoute

@Serializable
data object UpdatesRoute

private data class NavDestinationItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendlyApp(
    viewModel: SpendlyViewModel,
    widthSizeClass: WindowWidthSizeClass
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activeNotification by viewModel.activeNotification.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntity?>(null) }
    var expensePendingDelete by remember { mutableStateOf<ExpenseEntity?>(null) }

    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact

    val navItems = remember {
        listOf(
            NavDestinationItem(
                route = DashboardRoute,
                labelRes = R.string.nav_dashboard,
                selectedIcon = Icons.Rounded.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard,
                testTag = "nav_dashboard"
            ),
            NavDestinationItem(
                route = ExpensesRoute,
                labelRes = R.string.nav_expenses,
                selectedIcon = Icons.Rounded.ReceiptLong,
                unselectedIcon = Icons.Outlined.ReceiptLong,
                testTag = "nav_expenses"
            ),
            NavDestinationItem(
                route = BudgetsRoute,
                labelRes = R.string.nav_budgets,
                selectedIcon = Icons.Rounded.AccountBalanceWallet,
                unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                testTag = "nav_budgets"
            ),
            NavDestinationItem(
                route = UpdatesRoute,
                labelRes = R.string.nav_updates,
                selectedIcon = Icons.Rounded.Notifications,
                unselectedIcon = Icons.Outlined.Notifications,
                testTag = "nav_updates"
            )
        )
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    fun navigateTopLevel(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openAddExpense = {
        editingExpense = null
        showExpenseSheet = true
    }

    val openEditExpense: (ExpenseEntity) -> Unit = { expense ->
        editingExpense = expense
        showExpenseSheet = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.statusBarsPadding()
                ) {
                    navItems.forEach { item ->
                        val selected = currentDestination?.hasRoute(item.route::class) == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTopLevel(item.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = stringResource(item.labelRes)
                                )
                            },
                            label = { Text(stringResource(item.labelRes)) },
                            modifier = Modifier.testTag(item.testTag)
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            navItems.forEach { item ->
                                val selected = currentDestination?.hasRoute(item.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                            contentDescription = stringResource(item.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    ExtendedFloatingActionButton(
                        onClick = openAddExpense,
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_expense)
                            )
                        },
                        text = { Text(stringResource(R.string.action_add_expense)) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_expense_fab")
                    )
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = DashboardRoute,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    composable<DashboardRoute> {
                        DashboardScreen(
                            uiState = uiState,
                            onPreviousMonth = viewModel::selectPreviousMonth,
                            onNextMonth = viewModel::selectNextMonth,
                            onOpenBudgets = { navigateTopLevel(BudgetsRoute) },
                            onLoadDemoBudget = viewModel::loadRealWorldDemoBudget,
                            onCategoryClick = { categoryId ->
                                viewModel.setCategoryFilter(categoryId)
                                navigateTopLevel(ExpensesRoute)
                            },
                            onSeeAllExpenses = {
                                viewModel.clearFilters()
                                navigateTopLevel(ExpensesRoute)
                            },
                            onEditExpense = openEditExpense,
                            onRequestDeleteExpense = { expensePendingDelete = it }
                        )
                    }

                    composable<ExpensesRoute> {
                        ExpensesScreen(
                            uiState = uiState,
                            onPreviousMonth = viewModel::selectPreviousMonth,
                            onNextMonth = viewModel::selectNextMonth,
                            onCategoryFilterChange = viewModel::setCategoryFilter,
                            onPaymentMethodFilterChange = viewModel::setPaymentMethodFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onClearFilters = viewModel::clearFilters,
                            onEditExpense = openEditExpense,
                            onRequestDeleteExpense = { expensePendingDelete = it }
                        )
                    }

                    composable<BudgetsRoute> {
                        BudgetSetupScreen(
                            uiState = uiState,
                            onPreviousMonth = viewModel::selectPreviousMonth,
                            onNextMonth = viewModel::selectNextMonth,
                            onSaveMonthlyBudget = viewModel::saveMonthlyBudget,
                            onSaveCategoryBudget = viewModel::saveCategoryBudget,
                            onCreateCategory = viewModel::createCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onCopyPreviousMonth = viewModel::copyFromPreviousMonth,
                            onLoadDemoBudget = viewModel::loadRealWorldDemoBudget,
                            onResetAllData = viewModel::resetAllData
                        )
                    }

                    composable<UpdatesRoute> {
                        UpdatesScreen(
                            uiState = uiState,
                            onSelectMonthFromSummary = { monthKey ->
                                viewModel.selectMonth(monthKey)
                                navigateTopLevel(DashboardRoute)
                            }
                        )
                    }
                }
            }
        }

        FriendlyNotificationBanner(
            notification = activeNotification,
            onDismiss = viewModel::dismissNotification,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 6.dp)
        )
    }

    if (showExpenseSheet) {
        val defaultDateForMonth = remember(uiState.selectedMonth) {
            val today = LocalDate.now()
            if (YearMonth.from(today) == uiState.selectedMonth) {
                today
            } else {
                uiState.selectedMonth.atDay(1).coerceAtMost(today)
            }
        }
        AddEditExpenseSheet(
            categories = uiState.categories,
            editingExpense = editingExpense,
            initialDate = defaultDateForMonth,
            isSaving = uiState.isSaving,
            onDismiss = {
                showExpenseSheet = false
                editingExpense = null
            },
            onSubmit = { amount, category, method, date, description, merchant, notes, onError ->
                val target = editingExpense
                if (target == null) {
                    viewModel.addExpense(
                        rawAmount = amount,
                        category = category,
                        paymentMethod = method,
                        expenseDate = date,
                        description = description,
                        merchant = merchant,
                        notes = notes,
                        onSuccess = {
                            showExpenseSheet = false
                            editingExpense = null
                        },
                        onError = onError
                    )
                } else {
                    viewModel.updateExpense(
                        expenseId = target.id,
                        rawAmount = amount,
                        category = category,
                        paymentMethod = method,
                        expenseDate = date,
                        description = description,
                        merchant = merchant,
                        notes = notes,
                        onSuccess = {
                            showExpenseSheet = false
                            editingExpense = null
                        },
                        onError = onError
                    )
                }
            }
        )
    }

    expensePendingDelete?.let { exp ->
        val formattedAmt = SpendlyConfig.formatCurrency(SpendlyCalculations.toDecimal(exp.amount))
        AlertDialog(
            onDismissRequest = { expensePendingDelete = null },
            title = { Text(stringResource(R.string.dialog_delete_expense_title)) },
            text = {
                Text("Delete this $formattedAmt ${exp.categoryName} expense (${exp.description})? Category and monthly totals will recalculate automatically.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteExpense(exp.id)
                        expensePendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_expense_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { expensePendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
