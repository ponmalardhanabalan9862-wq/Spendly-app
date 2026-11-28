package com.spendly.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.spendly.app.R
import com.spendly.app.data.auth.attemptAutoSignIn
import com.spendly.app.data.auth.authStateFlow
import com.spendly.app.data.auth.deleteAuthenticatedFirebaseAccount
import com.spendly.app.data.auth.signOutUser
import com.spendly.app.data.remote.ExpenseDoc
import com.spendly.app.data.remote.ThemeModePreference
import com.spendly.app.data.repository.SpendlyRepository
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.ui.components.AddEditExpenseSheet
import com.spendly.app.ui.components.FriendlyNotificationBanner
import com.spendly.app.ui.components.SpendlyBrandLogo
import com.spendly.app.ui.screens.AnalyticsScreen
import com.spendly.app.ui.screens.BudgetSetupScreen
import com.spendly.app.ui.screens.DashboardScreen
import com.spendly.app.ui.screens.ExpensesScreen
import com.spendly.app.ui.screens.ForgotPasswordScreen
import com.spendly.app.ui.screens.LoginScreen
import com.spendly.app.ui.screens.ProfileScreen
import com.spendly.app.ui.screens.PublicHomeScreen
import com.spendly.app.ui.screens.SavingsGoalsScreen
import com.spendly.app.ui.screens.SettingsScreen
import com.spendly.app.ui.screens.SignUpScreen
import com.spendly.app.ui.theme.SpendlyTheme
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth

// Public Routes
@Serializable
data object PublicHomeRoute

@Serializable
data object LoginRoute

@Serializable
data object SignUpRoute

@Serializable
data object ForgotPasswordRoute

// Authenticated Routes
@Serializable
data object DashboardRoute

@Serializable
data object TransactionsRoute

@Serializable
data object BudgetsRoute

@Serializable
data object AnalyticsRoute

@Serializable
data object SavingsRoute

@Serializable
data object ProfileRoute

@Serializable
data object SettingsRoute

private data class NavDestinationItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun SpendlyRootApp(
    repository: SpendlyRepository,
    widthSizeClass: WindowWidthSizeClass
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val authUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )
    var checkingAutoSignIn by remember { mutableStateOf(Firebase.auth.currentUser == null) }
    var preferredSignUpName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { checkingAutoSignIn = false },
                onUnauthenticated = { checkingAutoSignIn = false },
                scope = this
            )
        } else {
            checkingAutoSignIn = false
        }
    }

    val currentUser = authUser
    if (checkingAutoSignIn && currentUser == null) {
        SpendlyTheme {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        SpendlyBrandLogo(iconSize = 56.dp, showWordmark = true)
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
        return
    }

    if (currentUser == null) {
        SpendlyTheme {
            PublicSpendlyFlow(
                credentialManager = credentialManager,
                onPreferredNameCaptured = { preferredSignUpName = it }
            )
        }
    } else {
        key(currentUser.uid) {
            val viewModel: SpendlyViewModel = viewModel(
                key = currentUser.uid,
                factory = SpendlyViewModel.Factory(
                    repository = repository,
                    userId = currentUser.uid,
                    initialDisplayName = preferredSignUpName ?: currentUser.displayName,
                    initialEmail = currentUser.email
                )
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val useDarkTheme = when (uiState.themeMode) {
                ThemeModePreference.SYSTEM -> systemDark
                ThemeModePreference.LIGHT -> false
                ThemeModePreference.DARK -> true
            }

            SpendlyTheme(darkTheme = useDarkTheme) {
                AuthenticatedSpendlyShell(
                    user = currentUser,
                    viewModel = viewModel,
                    uiState = uiState,
                    credentialManager = credentialManager,
                    widthSizeClass = widthSizeClass,
                    onSignedOut = { preferredSignUpName = null }
                )
            }
        }
    }
}

@Composable
private fun PublicSpendlyFlow(
    credentialManager: CredentialManager,
    onPreferredNameCaptured: (String?) -> Unit
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = PublicHomeRoute,
        modifier = Modifier.fillMaxSize()
    ) {
        composable<PublicHomeRoute> {
            PublicHomeScreen(
                onNavigateToLogin = { navController.navigate(LoginRoute) },
                onNavigateToSignUp = { navController.navigate(SignUpRoute) }
            )
        }
        composable<LoginRoute> {
            LoginScreen(
                credentialManager = credentialManager,
                onNavigateBackHome = { navController.popBackStack() },
                onNavigateToSignUp = {
                    navController.navigate(SignUpRoute) {
                        popUpTo(PublicHomeRoute)
                    }
                },
                onNavigateToForgotPassword = { navController.navigate(ForgotPasswordRoute) },
                onLoginSuccess = { /* Firebase authStateFlow automatically transitions to AuthenticatedSpendlyShell */ }
            )
        }
        composable<SignUpRoute> {
            SignUpScreen(
                credentialManager = credentialManager,
                onNavigateBackHome = { navController.popBackStack() },
                onNavigateToLogin = {
                    navController.navigate(LoginRoute) {
                        popUpTo(PublicHomeRoute)
                    }
                },
                onSignUpSuccess = { preferredName ->
                    onPreferredNameCaptured(preferredName)
                }
            )
        }
        composable<ForgotPasswordRoute> {
            ForgotPasswordScreen(
                onNavigateBackToLogin = { navController.popBackStack() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedSpendlyShell(
    user: FirebaseUser,
    viewModel: SpendlyViewModel,
    uiState: SpendlyUiState,
    credentialManager: CredentialManager,
    widthSizeClass: WindowWidthSizeClass,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activeNotification by viewModel.activeNotification.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    var showExpenseSheet by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseDoc?>(null) }
    var expensePendingDelete by remember { mutableStateOf<ExpenseDoc?>(null) }
    var showProfileMenu by remember { mutableStateOf(false) }
    var showLogoutConfirmDialog by remember { mutableStateOf(false) }

    val useNavigationRail = widthSizeClass != WindowWidthSizeClass.Compact
    val isProfileScreen = currentDestination?.hasRoute(ProfileRoute::class) == true
    val isSettingsScreen = currentDestination?.hasRoute(SettingsRoute::class) == true
    val isSecondaryRoute = isProfileScreen || isSettingsScreen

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
                route = TransactionsRoute,
                labelRes = R.string.nav_transactions,
                selectedIcon = Icons.Rounded.ReceiptLong,
                unselectedIcon = Icons.Outlined.ReceiptLong,
                testTag = "nav_transactions"
            ),
            NavDestinationItem(
                route = BudgetsRoute,
                labelRes = R.string.nav_budgets,
                selectedIcon = Icons.Rounded.AccountBalanceWallet,
                unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                testTag = "nav_budgets"
            ),
            NavDestinationItem(
                route = AnalyticsRoute,
                labelRes = R.string.nav_analytics,
                selectedIcon = Icons.Rounded.BarChart,
                unselectedIcon = Icons.Outlined.BarChart,
                testTag = "nav_analytics"
            ),
            NavDestinationItem(
                route = SavingsRoute,
                labelRes = R.string.nav_savings,
                selectedIcon = Icons.Rounded.Savings,
                unselectedIcon = Icons.Outlined.Savings,
                testTag = "nav_savings"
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

    val openEditExpense: (ExpenseDoc) -> Unit = { expense ->
        editingExpense = expense
        showExpenseSheet = true
    }

    val avatarEmoji = uiState.userProfile?.avatarEmoji ?: "🌿"
    val profileMenuCd = stringResource(R.string.cd_profile_menu)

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
                    TopAppBar(
                        title = {
                            if (isProfileScreen) {
                                Text(
                                    text = stringResource(R.string.nav_profile),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            } else if (isSettingsScreen) {
                                Text(
                                    text = stringResource(R.string.nav_settings),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                SpendlyBrandLogo(iconSize = 32.dp, showWordmark = true)
                            }
                        },
                        navigationIcon = {
                            if (isSecondaryRoute) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("top_bar_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_navigate_back)
                                    )
                                }
                            }
                        },
                        actions = {
                            Box(modifier = Modifier.padding(end = 8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .clickable { showProfileMenu = true }
                                        .semantics { contentDescription = profileMenuCd }
                                        .testTag("header_profile_menu_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = avatarEmoji,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }

                                DropdownMenu(
                                    expanded = showProfileMenu,
                                    onDismissRequest = { showProfileMenu = false }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = uiState.userProfile?.fullName?.ifBlank { null }
                                                ?: user.displayName
                                                ?: "Spendly Member",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = uiState.userProfile?.email?.ifBlank { null }
                                                ?: user.email.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nav_profile)) },
                                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                        onClick = {
                                            showProfileMenu = false
                                            navController.navigate(ProfileRoute) { launchSingleTop = true }
                                        },
                                        modifier = Modifier.testTag("menu_profile_item")
                                    )
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.nav_settings)) },
                                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                                        onClick = {
                                            showProfileMenu = false
                                            navController.navigate(SettingsRoute) { launchSingleTop = true }
                                        },
                                        modifier = Modifier.testTag("menu_settings_item")
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = stringResource(R.string.auth_logout),
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showProfileMenu = false
                                            showLogoutConfirmDialog = true
                                        },
                                        modifier = Modifier.testTag("menu_logout_item")
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && !isSecondaryRoute) {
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
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (!isSecondaryRoute) {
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
                            onMonthSelected = viewModel::selectMonthNumber,
                            onYearSelected = viewModel::selectYear,
                            onOpenBudgets = { navigateTopLevel(BudgetsRoute) },
                            onOpenAnalytics = { navigateTopLevel(AnalyticsRoute) },
                            onOpenSavings = { navigateTopLevel(SavingsRoute) },
                            onLoadDemoBudget = viewModel::loadRealWorldDemoBudget,
                            onCategoryClick = { categoryId ->
                                viewModel.setCategoryFilter(categoryId)
                                navigateTopLevel(TransactionsRoute)
                            },
                            onSeeAllExpenses = {
                                viewModel.clearFilters()
                                navigateTopLevel(TransactionsRoute)
                            },
                            onEditExpense = openEditExpense,
                            onRequestDeleteExpense = { expensePendingDelete = it },
                            onDismissError = viewModel::clearErrorMessage
                        )
                    }

                    composable<TransactionsRoute> {
                        ExpensesScreen(
                            uiState = uiState,
                            onMonthSelected = viewModel::selectMonthNumber,
                            onYearSelected = viewModel::selectYear,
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
                            onMonthSelected = viewModel::selectMonthNumber,
                            onYearSelected = viewModel::selectYear,
                            onSaveMonthlyBudget = viewModel::saveMonthlyBudget,
                            onSaveCategoryBudget = viewModel::saveCategoryBudget,
                            onCreateCategory = viewModel::createCategory,
                            onDeleteCategory = viewModel::deleteCategory,
                            onCopyPreviousMonth = viewModel::copyFromPreviousMonth,
                            onLoadDemoBudget = viewModel::loadRealWorldDemoBudget,
                            onResetAllData = viewModel::resetAllData
                        )
                    }

                    composable<AnalyticsRoute> {
                        AnalyticsScreen(
                            uiState = uiState,
                            onMonthSelected = viewModel::selectMonthNumber,
                            onYearSelected = viewModel::selectYear,
                            onSelectMonthFromSummary = { monthKey ->
                                viewModel.selectMonth(monthKey)
                                navigateTopLevel(DashboardRoute)
                            }
                        )
                    }

                    composable<SavingsRoute> {
                        SavingsGoalsScreen(
                            uiState = uiState,
                            onMonthSelected = viewModel::selectMonthNumber,
                            onYearSelected = viewModel::selectYear,
                            onSaveGoal = viewModel::saveSavingsGoal,
                            onAddContribution = viewModel::addSavingsContribution,
                            onDeleteGoal = viewModel::deleteSavingsGoal
                        )
                    }

                    composable<ProfileRoute> {
                        ProfileScreen(
                            uiState = uiState,
                            authEmail = user.email,
                            onSaveProfile = viewModel::updateProfile,
                            onOpenSettings = {
                                navController.navigate(SettingsRoute) { launchSingleTop = true }
                            },
                            onRequestLogout = { showLogoutConfirmDialog = true }
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            uiState = uiState,
                            authEmail = user.email,
                            isEmailVerified = user.isEmailVerified,
                            onUpdateProfile = viewModel::updateProfile,
                            onUpdateThemeMode = { mode ->
                                viewModel.updateSettings(themeMode = mode)
                            },
                            onUpdateNotificationPrefs = { exp, caution, over, tone ->
                                viewModel.updateSettings(
                                    expenseAlertsEnabled = exp,
                                    budgetCautionAlertsEnabled = caution,
                                    overBudgetAlertsEnabled = over,
                                    friendlyToneEnabled = tone
                                )
                            },
                            onUpdateRememberMe = { enabled ->
                                viewModel.updateSettings(
                                    context = context,
                                    rememberMeEnabled = enabled
                                )
                            },
                            onLoadDemoBudget = viewModel::loadRealWorldDemoBudget,
                            onResetFinancialData = viewModel::resetAllData,
                            onRequestLogout = { showLogoutConfirmDialog = true },
                            onConfirmDeleteAccount = { onError ->
                                viewModel.deleteAllUserCloudData { dataResult ->
                                    dataResult.fold(
                                        onSuccess = {
                                            scope.launch {
                                                val authResult = deleteAuthenticatedFirebaseAccount(
                                                    credentialManager
                                                )
                                                authResult.fold(
                                                    onSuccess = { onSignedOut() },
                                                    onFailure = { err ->
                                                        onError(
                                                            err.localizedMessage
                                                                ?: "Cloud data cleared, but re-authentication is required to delete your Firebase account. Please log out, sign back in, and retry."
                                                        )
                                                    }
                                                )
                                            }
                                        },
                                        onFailure = { err ->
                                            onError(
                                                err.localizedMessage
                                                    ?: "Failed to remove cloud data. Please try again."
                                            )
                                        }
                                    )
                                }
                            },
                            onFeedbackMessage = viewModel::showMessage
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
                Text("Delete this $formattedAmt ${exp.categoryName} transaction (${exp.description})? Category and monthly totals will recalculate automatically.")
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

    if (showLogoutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirmDialog = false },
            title = { Text(stringResource(R.string.dialog_logout_title)) },
            text = { Text(stringResource(R.string.dialog_logout_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirmDialog = false
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope,
                            onSignOutComplete = onSignedOut
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_logout_button")
                ) {
                    Text(stringResource(R.string.auth_logout))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirmDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
