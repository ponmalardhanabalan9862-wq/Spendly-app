package com.spendly.app.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spendly.app.R
import com.spendly.app.data.remote.ExpenseDoc
import com.spendly.app.domain.PaymentMethod
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.ui.SpendlyUiState
import com.spendly.app.ui.components.ExpenseRowCard
import com.spendly.app.ui.components.MonthYearDropdownBar
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ExpensesScreen(
    uiState: SpendlyUiState,
    onMonthSelected: (Int) -> Unit,
    onYearSelected: (Int) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onPaymentMethodFilterChange: (PaymentMethod?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onEditExpense: (ExpenseDoc) -> Unit,
    onRequestDeleteExpense: (ExpenseDoc) -> Unit,
    modifier: Modifier = Modifier
) {
    val categoryIconMap = remember(uiState.categories) {
        uiState.categories.associate { it.id to it.icon }
    }
    val filteredExpenses = uiState.filteredExpenses
    val groupedByDate = remember(filteredExpenses) {
        filteredExpenses.groupBy { it.expenseDate }
    }
    val filteredTotal = remember(filteredExpenses) {
        filteredExpenses.fold(BigDecimal.ZERO.setScale(2)) { acc, item ->
            acc + SpendlyCalculations.toDecimal(item.amount)
        }
    }
    val hasActiveFilter = uiState.filterCategoryId != null ||
        uiState.filterPaymentMethod != null ||
        uiState.searchQuery.isNotBlank()

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("expenses_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "expenses_month_year_bar") {
                MonthYearDropdownBar(
                    selectedMonth = uiState.selectedMonth,
                    availableYears = uiState.availableYears,
                    onMonthSelected = onMonthSelected,
                    onYearSelected = onYearSelected
                )
            }

            item(key = "expenses_search") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.label_search_expenses)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("expenses_search_input")
                )
            }

            item(key = "payment_filter_row") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    item {
                        FilterChip(
                            selected = uiState.filterPaymentMethod == null,
                            onClick = { onPaymentMethodFilterChange(null) },
                            label = { Text(stringResource(R.string.label_all)) },
                            modifier = Modifier.testTag("filter_payment_all")
                        )
                    }
                    items(PaymentMethod.entries) { method ->
                        FilterChip(
                            selected = uiState.filterPaymentMethod == method,
                            onClick = {
                                onPaymentMethodFilterChange(
                                    if (uiState.filterPaymentMethod == method) null else method
                                )
                            },
                            label = { Text(method.displayName) },
                            modifier = Modifier.testTag("filter_payment_${method.code.lowercase()}")
                        )
                    }
                }
            }

            if (uiState.categories.isNotEmpty()) {
                item(key = "category_filter_row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = uiState.filterCategoryId == null,
                                onClick = { onCategoryFilterChange(null) },
                                label = { Text("All Categories") },
                                modifier = Modifier.testTag("filter_category_all")
                            )
                        }
                        items(uiState.categories, key = { "filter_cat_${it.id}" }) { cat ->
                            FilterChip(
                                selected = uiState.filterCategoryId == cat.id,
                                onClick = {
                                    onCategoryFilterChange(
                                        if (uiState.filterCategoryId == cat.id) null else cat.id
                                    )
                                },
                                label = { Text("${cat.icon} ${cat.name}") },
                                modifier = Modifier.testTag("filter_category_${cat.name.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                }
            }

            item(key = "filtered_summary_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredExpenses.size} ${if (filteredExpenses.size == 1) "transaction" else "transactions"} • ${SpendlyConfig.formatCurrency(filteredTotal)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = onClearFilters,
                            modifier = Modifier.testTag("clear_all_filters_button")
                        ) {
                            Text("Clear filters")
                        }
                    }
                }
            }

            if (filteredExpenses.isEmpty()) {
                item(key = "empty_expenses") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (hasActiveFilter) "No matching transactions" else stringResource(R.string.empty_expenses_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = if (hasActiveFilter) {
                                    "Try clearing your category, payment, or search filters."
                                } else {
                                    stringResource(R.string.empty_expenses_subtitle)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                groupedByDate.forEach { (dateIso, dayExpenses) ->
                    val dayTotal = dayExpenses.fold(BigDecimal.ZERO.setScale(2)) { acc, e ->
                        acc + SpendlyCalculations.toDecimal(e.amount)
                    }
                    item(key = "date_header_$dateIso") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatSectionDate(dateIso),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = SpendlyConfig.formatCurrency(dayTotal),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(
                        items = dayExpenses,
                        key = { "exp_row_${it.id}" }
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
}

private fun formatSectionDate(dateIso: String): String {
    val parsed = runCatching { LocalDate.parse(dateIso) }.getOrNull() ?: return dateIso
    val today = LocalDate.now()
    return when (parsed) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> parsed.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.getDefault()))
    }
}
