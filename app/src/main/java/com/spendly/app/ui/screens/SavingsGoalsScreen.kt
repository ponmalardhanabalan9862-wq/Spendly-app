package com.spendly.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.spendly.app.R
import com.spendly.app.data.remote.SavingsGoalDoc
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.ui.SpendlyUiState
import com.spendly.app.ui.components.MonthYearDropdownBar
import java.math.BigDecimal

@Composable
fun SavingsGoalsScreen(
    uiState: SpendlyUiState,
    onMonthSelected: (Int) -> Unit,
    onYearSelected: (Int) -> Unit,
    onSaveGoal: (
        goalId: String?,
        name: String,
        icon: String,
        targetAmount: String,
        savedAmount: String,
        targetMonth: String?,
        notes: String?,
        onResult: (String?) -> Unit
    ) -> Unit,
    onAddContribution: (SavingsGoalDoc, String, (String?) -> Unit) -> Unit,
    onDeleteGoal: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalDoc?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoalDoc?>(null) }
    var deletingGoal by remember { mutableStateOf<SavingsGoalDoc?>(null) }

    val overallProgress = if (uiState.totalSavingsTarget > BigDecimal.ZERO) {
        (uiState.totalSavingsSaved.toFloat() / uiState.totalSavingsTarget.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("savings_goals_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "savings_month_year_bar") {
                MonthYearDropdownBar(
                    selectedMonth = uiState.selectedMonth,
                    availableYears = uiState.availableYears,
                    onMonthSelected = onMonthSelected,
                    onYearSelected = onYearSelected
                )
            }

            item(key = "monthly_savings_overview") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                            Column {
                                Text(
                                    text = "Net Savings • ${uiState.selectedMonthLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = SpendlyConfig.formatCurrency(uiState.monthlyNetSavings),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = if (uiState.monthlyNetSavings < BigDecimal.ZERO) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "${String.format("%.1f", uiState.monthlySavingsRatePercent)}% rate",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "Total Saved in Goals",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = SpendlyConfig.formatCurrency(uiState.totalSavingsSaved),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "Combined Target",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = SpendlyConfig.formatCurrency(uiState.totalSavingsTarget),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        if (uiState.totalSavingsTarget > BigDecimal.ZERO) {
                            LinearProgressIndicator(
                                progress = { overallProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round
                            )
                        }
                    }
                }
            }

            item(key = "goals_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.label_savings_goals)} (${uiState.savingsGoals.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Button(
                        onClick = { showCreateDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("add_savings_goal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_goal))
                    }
                }
            }

            if (uiState.savingsGoals.isEmpty()) {
                item(key = "empty_savings_goals") {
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
                                imageVector = Icons.Rounded.Savings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.empty_savings_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_savings_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(uiState.savingsGoals, key = { "goal_${it.id}" }) { goal ->
                    SavingsGoalCard(
                        goal = goal,
                        onAddSavings = { contributingGoal = goal },
                        onEdit = { editingGoal = goal },
                        onDelete = { deletingGoal = goal }
                    )
                }
            }
        }
    }

    if (showCreateDialog || editingGoal != null) {
        SavingsGoalEditorDialog(
            editingGoal = editingGoal,
            defaultTargetMonth = uiState.selectedMonthKey,
            onDismiss = {
                showCreateDialog = false
                editingGoal = null
            },
            onSave = { name, icon, target, saved, targetMonth, notes, onError ->
                onSaveGoal(
                    editingGoal?.id,
                    name,
                    icon,
                    target,
                    saved,
                    targetMonth,
                    notes
                ) { err ->
                    if (err == null) {
                        showCreateDialog = false
                        editingGoal = null
                    } else {
                        onError(err)
                    }
                }
            }
        )
    }

    contributingGoal?.let { goal ->
        AddSavingsContributionDialog(
            goal = goal,
            onDismiss = { contributingGoal = null },
            onSubmit = { amount, onError ->
                onAddContribution(goal, amount) { err ->
                    if (err == null) contributingGoal = null else onError(err)
                }
            }
        )
    }

    deletingGoal?.let { goal ->
        AlertDialog(
            onDismissRequest = { deletingGoal = null },
            title = { Text("Delete savings goal?") },
            text = { Text("Remove '${goal.name}' from your savings goals?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteGoal(goal.id, goal.name)
                        deletingGoal = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingGoal = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SavingsGoalCard(
    goal: SavingsGoalDoc,
    onAddSavings: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val target = SpendlyCalculations.toDecimal(goal.targetAmount)
    val saved = SpendlyCalculations.toDecimal(goal.savedAmount)
    val remaining = SpendlyCalculations.toDecimal((target - saved).max(BigDecimal.ZERO))
    val progress = if (target > BigDecimal.ZERO) {
        (saved.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val percent = (progress * 100f).toInt()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_${goal.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = goal.icon, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${SpendlyConfig.formatCurrency(saved)} of ${SpendlyConfig.formatCurrency(target)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (remaining <= BigDecimal.ZERO) {
                        "Goal reached!"
                    } else {
                        "${SpendlyConfig.formatCurrency(remaining)} to go"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onAddSavings,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("add_contribution_${goal.id}")
                    ) {
                        Text(stringResource(R.string.action_add_savings))
                    }
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${goal.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${goal.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavingsGoalEditorDialog(
    editingGoal: SavingsGoalDoc?,
    defaultTargetMonth: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String?, String?, (String) -> Unit) -> Unit
) {
    val icons = listOf("🎯", "🛡️", "✈️", "🏠", "🚗", "🎓", "💻", "💍", "🌴")
    var name by remember(editingGoal) { mutableStateOf(editingGoal?.name ?: "") }
    var selectedIcon by remember(editingGoal) { mutableStateOf(editingGoal?.icon ?: icons.first()) }
    var target by remember(editingGoal) {
        mutableStateOf(editingGoal?.targetAmount?.removeSuffix(".00") ?: "")
    }
    var saved by remember(editingGoal) {
        mutableStateOf(editingGoal?.savedAmount?.removeSuffix(".00") ?: "0")
    }
    var targetMonth by remember(editingGoal) {
        mutableStateOf(editingGoal?.targetMonth ?: defaultTargetMonth)
    }
    var notes by remember(editingGoal) { mutableStateOf(editingGoal?.notes ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingGoal == null) "New Savings Goal" else "Edit Savings Goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Goal Name") },
                    placeholder = { Text("e.g. Emergency Fund") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = true,
                    modifier = Modifier.testTag("goal_name_input")
                )
                OutlinedTextField(
                    value = target,
                    onValueChange = {
                        if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            target = it; error = null
                        }
                    },
                    label = { Text("Target Amount (${SpendlyConfig.CURRENCY_SYMBOL})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.testTag("goal_target_input")
                )
                OutlinedTextField(
                    value = saved,
                    onValueChange = {
                        if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            saved = it; error = null
                        }
                    },
                    label = { Text("Saved So Far (${SpendlyConfig.CURRENCY_SYMBOL})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.testTag("goal_saved_input")
                )
                OutlinedTextField(
                    value = targetMonth,
                    onValueChange = { targetMonth = it },
                    label = { Text("Target Month (optional, YYYY-MM)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(stringResource(R.string.label_notes_optional)) },
                    singleLine = true
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    icons.forEach { emoji ->
                        val selected = selectedIcon == emoji
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                                .clickable { selectedIcon = emoji },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(emoji, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        selectedIcon,
                        target,
                        saved.ifBlank { "0" },
                        targetMonth.takeIf { it.isNotBlank() },
                        notes.takeIf { it.isNotBlank() }
                    ) { error = it }
                },
                modifier = Modifier.testTag("save_goal_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun AddSavingsContributionDialog(
    goal: SavingsGoalDoc,
    onDismiss: () -> Unit,
    onSubmit: (String, (String) -> Unit) -> Unit
) {
    var amount by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${goal.icon} ${goal.name}") },
        text = {
            OutlinedTextField(
                value = amount,
                onValueChange = {
                    if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                        amount = it; error = null
                    }
                },
                label = { Text("Contribution (${SpendlyConfig.CURRENCY_SYMBOL})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { msg -> { Text(msg) } },
                modifier = Modifier.testTag("savings_contribution_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(amount) { error = it } },
                modifier = Modifier.testTag("confirm_contribution_button")
            ) {
                Text(stringResource(R.string.action_add_savings))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
