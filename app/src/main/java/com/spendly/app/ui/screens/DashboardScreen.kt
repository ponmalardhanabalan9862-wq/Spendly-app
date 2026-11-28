package com.spendly.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spendly.app.R
import com.spendly.app.data.local.ExpenseEntity
import com.spendly.app.domain.CategorySummary
import com.spendly.app.domain.DashboardTotals
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.ui.SpendlyUiState
import com.spendly.app.ui.components.BudgetStatusBadge
import com.spendly.app.ui.components.ExpenseRowCard
import com.spendly.app.ui.components.MonthSwitcherHeader
import com.spendly.app.ui.components.PaymentMethodBreakdownCard
import com.spendly.app.ui.theme.LocalSpendlyColors
import java.math.BigDecimal

@Composable
fun DashboardScreen(
    uiState: SpendlyUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenBudgets: () -> Unit,
    onLoadDemoBudget: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onSeeAllExpenses: () -> Unit,
    onEditExpense: (ExpenseEntity) -> Unit,
    onRequestDeleteExpense: (ExpenseEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryIconMap = uiState.categories.associate { it.id to it.icon }
    val hasBudgetOrExpenses = uiState.dashboardTotals.totalIncome > BigDecimal.ZERO ||
        uiState.categorySummaries.isNotEmpty() ||
        uiState.expenses.isNotEmpty()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "month_header") {
                MonthSwitcherHeader(
                    monthLabel = uiState.selectedMonthLabel,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth
                )
            }

            item(key = "hero_card") {
                HeroBudgetCard(
                    totals = uiState.dashboardTotals,
                    budgetNotes = uiState.monthlyBudget?.notes,
                    onOpenBudgets = onOpenBudgets
                )
            }

            if (!hasBudgetOrExpenses) {
                item(key = "onboarding_cta") {
                    EmptyMonthSetupCard(
                        onOpenBudgets = onOpenBudgets,
                        onLoadDemoBudget = onLoadDemoBudget
                    )
                }
            }

            item(key = "payment_breakdown") {
                PaymentMethodBreakdownCard(paymentTotals = uiState.paymentTotals)
            }

            if (uiState.categorySummaries.isNotEmpty()) {
                item(key = "categories_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_categories),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onOpenBudgets,
                            modifier = Modifier.testTag("dashboard_manage_budgets_button")
                        ) {
                            Text("Manage")
                        }
                    }
                }

                items(
                    items = uiState.categorySummaries,
                    key = { "cat_summary_${it.categoryId}" }
                ) { summary ->
                    CategoryBudgetProgressCard(
                        summary = summary,
                        onClick = { onCategoryClick(summary.categoryId) }
                    )
                }
            }

            if (uiState.expenses.isNotEmpty()) {
                item(key = "recent_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.label_recent_expenses),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onSeeAllExpenses,
                            modifier = Modifier.testTag("dashboard_see_all_expenses_button")
                        ) {
                            Text(stringResource(R.string.action_see_all))
                        }
                    }
                }

                items(
                    items = uiState.expenses.take(5),
                    key = { "recent_exp_${it.id}" }
                ) { expense ->
                    ExpenseRowCard(
                        expense = expense,
                        emoji = SpendlyConfig.emojiForCategory(
                            expense.categoryName,
                            categoryIconMap[expense.categoryId]
                        ),
                        onClick = { onEditExpense(expense) },
                        onDeleteClick = { onRequestDeleteExpense(expense) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroBudgetCard(
    totals: DashboardTotals,
    budgetNotes: String?,
    onOpenBudgets: () -> Unit
) {
    val semantic = LocalSpendlyColors.current
    val gradient = Brush.linearGradient(
        colors = listOf(semantic.heroStart, semantic.heroEnd)
    )
    val utilizationFraction = (totals.utilizationPercentage / 100.0).toFloat().coerceIn(0f, 1f)
    val isNegativeRemaining = totals.actualRemaining < BigDecimal.ZERO

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(gradient)
            .drawBehind {
                drawCircle(
                    color = Color.White.copy(alpha = 0.07f),
                    radius = size.width * 0.45f,
                    center = Offset(size.width * 0.92f, size.height * 0.1f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.05f),
                    radius = size.width * 0.3f,
                    center = Offset(size.width * 0.12f, size.height * 0.95f)
                )
            }
            .clickable(onClick = onOpenBudgets)
            .padding(22.dp)
            .testTag("hero_budget_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isNegativeRemaining) "Over Monthly Budget" else stringResource(R.string.label_remaining),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.82f)
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "${String.format("%.1f", totals.utilizationPercentage)}% ${stringResource(R.string.label_used)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = SpendlyConfig.formatCurrency(totals.actualRemaining),
                style = MaterialTheme.typography.displayLarge,
                color = if (isNegativeRemaining) Color(0xFFFFB4AB) else Color.White
            )

            if (!budgetNotes.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = budgetNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            LinearProgressIndicator(
                progress = { utilizationFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = if (totals.utilizationPercentage > 100.0) Color(0xFFFF8A80) else Color(0xFF7CDAC2),
                trackColor = Color.White.copy(alpha = 0.18f),
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeroStatColumn(
                    label = stringResource(R.string.label_monthly_budget),
                    value = SpendlyConfig.formatCurrency(totals.totalIncome),
                    modifier = Modifier.weight(1f)
                )
                HeroStatColumn(
                    label = stringResource(R.string.label_spent),
                    value = SpendlyConfig.formatCurrency(totals.totalActualSpending),
                    modifier = Modifier.weight(1f)
                )
                HeroStatColumn(
                    label = stringResource(R.string.label_unallocated),
                    value = SpendlyConfig.formatCurrency(totals.plannedBalance),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroStatColumn(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.7f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyMonthSetupCard(
    onOpenBudgets: () -> Unit,
    onLoadDemoBudget: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = stringResource(R.string.empty_dashboard_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.empty_dashboard_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onLoadDemoBudget,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("load_demo_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_load_demo),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenBudgets,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("setup_budget_cta_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Custom",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryBudgetProgressCard(
    summary: CategorySummary,
    onClick: () -> Unit
) {
    val semantic = LocalSpendlyColors.current
    val statusColor = semantic.colorFor(summary.budgetStatus)
    val usedFraction = if (summary.plannedAmount > BigDecimal.ZERO) {
        (summary.actualSpending.toFloat() / summary.plannedAmount.toFloat()).coerceIn(0f, 1f)
    } else if (summary.actualSpending > BigDecimal.ZERO) {
        1f
    } else {
        0f
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("category_summary_${summary.categoryName.lowercase().replace(" ", "_")}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = summary.icon, style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.categoryName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${SpendlyConfig.formatCurrency(summary.actualSpending)} of ${SpendlyConfig.formatCurrency(summary.plannedAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                BudgetStatusBadge(status = summary.budgetStatus)
            }

            Spacer(modifier = Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { usedFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(6.dp)),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (summary.isOverBudget) {
                        "Over by ${SpendlyConfig.formatCurrency(summary.overBudgetBy)}"
                    } else {
                        "${SpendlyConfig.formatCurrency(summary.remainingBalance)} left"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (summary.isOverBudget) statusColor else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${summary.expenseCount} ${if (summary.expenseCount == 1) "expense" else "expenses"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
