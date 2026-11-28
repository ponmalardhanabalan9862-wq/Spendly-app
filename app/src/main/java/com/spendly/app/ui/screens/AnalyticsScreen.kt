package com.spendly.app.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PieChartOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.spendly.app.R
import com.spendly.app.domain.BudgetStatus
import com.spendly.app.domain.CategorySummary
import com.spendly.app.domain.DashboardTotals
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.ui.SpendlyUiState
import com.spendly.app.ui.components.BudgetStatusBadge
import com.spendly.app.ui.components.MonthYearDropdownBar
import com.spendly.app.ui.components.PaymentMethodBreakdownCard
import com.spendly.app.ui.theme.LocalSpendlyColors
import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val CHART_PALETTE = listOf(
    Color(0xFF0F5C4D),
    Color(0xFFC87D20),
    Color(0xFF2B6CB0),
    Color(0xFF7C3AED),
    Color(0xFFD97706),
    Color(0xFF0891B2),
    Color(0xFFE11D48)
)

@Composable
fun AnalyticsScreen(
    uiState: SpendlyUiState,
    onMonthSelected: (Int) -> Unit,
    onYearSelected: (Int) -> Unit,
    onSelectMonthFromSummary: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSpendlyColors.current
    val timeFormatter = remember {
        DateTimeFormatter.ofPattern("dd MMM, hh:mm a", Locale.getDefault())
            .withZone(ZoneId.systemDefault())
    }
    val spendingCategories = remember(uiState.categorySummaries) {
        uiState.categorySummaries.filter { it.actualSpending > BigDecimal.ZERO }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("analytics_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "analytics_month_year_bar") {
                MonthYearDropdownBar(
                    selectedMonth = uiState.selectedMonth,
                    availableYears = uiState.availableYears,
                    onMonthSelected = onMonthSelected,
                    onYearSelected = onYearSelected
                )
            }

            item(key = "income_vs_expense_chart") {
                IncomeVsExpenseChartCard(
                    monthLabel = uiState.selectedMonthLabel,
                    totals = uiState.dashboardTotals
                )
            }

            item(key = "category_donut_chart") {
                ExpenseCategoryDonutCard(
                    monthLabel = uiState.selectedMonthLabel,
                    summaries = spendingCategories
                )
            }

            item(key = "analytics_payment_breakdown") {
                PaymentMethodBreakdownCard(paymentTotals = uiState.paymentTotals)
            }

            if (uiState.monthlyOverviews.isNotEmpty()) {
                item(key = "monthly_summaries_header") {
                    Text(
                        text = stringResource(R.string.label_monthly_summaries),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(
                    items = uiState.monthlyOverviews,
                    key = { "month_overview_${it.month}" }
                ) { overview ->
                    val isSelected = overview.month == uiState.selectedMonthKey
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onSelectMonthFromSummary(overview.month) }
                            .testTag("monthly_summary_${overview.month}"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = overview.displayLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${overview.expenseCount} ${if (overview.expenseCount == 1) "transaction" else "transactions"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                OverviewStat("Income", SpendlyConfig.formatCurrency(overview.totalIncome))
                                OverviewStat("Spent", SpendlyConfig.formatCurrency(overview.totalSpent))
                                OverviewStat(
                                    label = "Net Balance",
                                    value = SpendlyConfig.formatCurrency(overview.remaining),
                                    highlight = overview.remaining < BigDecimal.ZERO
                                )
                            }
                        }
                    }
                }
            }

            item(key = "friendly_updates_header") {
                Text(
                    text = stringResource(R.string.label_friendly_updates),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            if (uiState.messageHistory.isEmpty()) {
                item(key = "empty_updates") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.empty_updates_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_updates_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.messageHistory,
                    key = { "msg_${it.id}" }
                ) { item ->
                    val status = runCatching { BudgetStatus.valueOf(item.budgetStatus) }
                        .getOrDefault(BudgetStatus.POSITIVE)
                    val accent = semantic.colorFor(status)
                    val timestampLabel = item.createdAt?.toDate()?.time?.let { millis ->
                        timeFormatter.format(Instant.ofEpochMilli(millis))
                    } ?: "Just now"

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("message_history_${item.id}"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    BudgetStatusBadge(status = status)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${item.categoryName} • $timestampLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomeVsExpenseChartCard(
    monthLabel: String,
    totals: DashboardTotals
) {
    val income = totals.totalIncome.max(BigDecimal.ZERO)
    val spent = totals.totalActualSpending.max(BigDecimal.ZERO)
    val saved = totals.actualRemaining.max(BigDecimal.ZERO)
    val maxVal = listOf(income, spent, saved, BigDecimal.ONE).maxOrNull() ?: BigDecimal.ONE

    val incomeColor = MaterialTheme.colorScheme.primary
    val expenseColor = MaterialTheme.colorScheme.error
    val savingsColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("income_vs_expense_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_income_vs_expense),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalMetricBar(
                label = "Monthly Income",
                amount = totals.totalIncome,
                fraction = (income.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f),
                barColor = incomeColor,
                trackColor = trackColor
            )
            HorizontalMetricBar(
                label = "Total Expenses",
                amount = totals.totalActualSpending,
                fraction = (spent.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f),
                barColor = expenseColor,
                trackColor = trackColor
            )
            HorizontalMetricBar(
                label = if (totals.actualRemaining < BigDecimal.ZERO) "Deficit" else "Available / Savings",
                amount = totals.actualRemaining,
                fraction = (saved.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f),
                barColor = if (totals.actualRemaining < BigDecimal.ZERO) expenseColor else savingsColor,
                trackColor = trackColor
            )
        }
    }
}

@Composable
private fun HorizontalMetricBar(
    label: String,
    amount: BigDecimal,
    fraction: Float,
    barColor: Color,
    trackColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = SpendlyConfig.formatCurrency(amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            drawRoundRect(
                color = trackColor,
                cornerRadius = CornerRadius(12f, 12f),
                size = size
            )
            if (fraction > 0f) {
                drawRoundRect(
                    color = barColor,
                    cornerRadius = CornerRadius(12f, 12f),
                    size = Size(size.width * fraction, size.height)
                )
            }
        }
    }
}

@Composable
private fun ExpenseCategoryDonutCard(
    monthLabel: String,
    summaries: List<CategorySummary>
) {
    val totalSpent = remember(summaries) {
        summaries.fold(BigDecimal.ZERO.setScale(2)) { acc, item -> acc + item.actualSpending }
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_breakdown_chart_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_expense_breakdown),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = monthLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (summaries.isEmpty() || totalSpent <= BigDecimal.ZERO) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PieChartOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = "No expenses recorded for $monthLabel yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier.size(136.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 22.dp.toPx()
                            val diameter = size.minDimension - strokeWidth
                            val topLeft = Offset(
                                (size.width - diameter) / 2f,
                                (size.height - diameter) / 2f
                            )
                            val arcSize = Size(diameter, diameter)

                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth)
                            )

                            val totalFloat = totalSpent.toFloat()
                            var startAngle = -90f
                            summaries.forEachIndexed { index, summary ->
                                val sweep = (summary.actualSpending.toFloat() / totalFloat) * 360f
                                if (sweep > 0.5f) {
                                    drawArc(
                                        color = CHART_PALETTE[index % CHART_PALETTE.size],
                                        startAngle = startAngle,
                                        sweepAngle = (sweep - 1.5f).coerceAtLeast(1f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                    )
                                }
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = SpendlyConfig.formatCurrency(totalSpent),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        summaries.take(6).forEachIndexed { index, summary ->
                            val sharePct = (summary.actualSpending.toDouble() / totalSpent.toDouble()) * 100.0
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(CHART_PALETTE[index % CHART_PALETTE.size])
                                    )
                                    Text(
                                        text = "${summary.icon} ${summary.categoryName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${String.format("%.0f", sharePct)}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewStat(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
}
