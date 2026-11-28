package com.spendly.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.LockReset
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.spendly.app.R
import com.spendly.app.data.auth.sendPasswordResetEmail
import com.spendly.app.data.remote.ThemeModePreference
import com.spendly.app.ui.SpendlyUiState
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: SpendlyUiState,
    authEmail: String?,
    isEmailVerified: Boolean,
    onUpdateProfile: (fullName: String, avatarEmoji: String, onResult: (String?) -> Unit) -> Unit,
    onUpdateThemeMode: (ThemeModePreference) -> Unit,
    onUpdateNotificationPrefs: (
        expenseAlerts: Boolean?,
        cautionAlerts: Boolean?,
        overBudgetAlerts: Boolean?,
        friendlyTone: Boolean?
    ) -> Unit,
    onUpdateRememberMe: (Boolean) -> Unit,
    onLoadDemoBudget: () -> Unit,
    onResetFinancialData: () -> Unit,
    onRequestLogout: () -> Unit,
    onConfirmDeleteAccount: (onError: (String) -> Unit) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile = uiState.userProfile
    val resolvedEmail = profile?.email?.takeIf { it.isNotBlank() } ?: authEmail.orEmpty()

    var fullName by remember(profile?.fullName) { mutableStateOf(profile?.fullName ?: "") }
    var nameError by remember { mutableStateOf<String?>(null) }
    var sendingReset by remember { mutableStateOf(false) }
    var showResetDataDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("settings_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Personal Information
            item(key = "section_personal_info") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_personal),
                    icon = Icons.Rounded.Person
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            nameError = null
                        },
                        label = { Text("Full Name") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        singleLine = true,
                        isError = nameError != null,
                        supportingText = nameError?.let { msg -> { Text(msg) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_full_name_input")
                    )
                    OutlinedTextField(
                        value = resolvedEmail.ifBlank { "Google Account" },
                        onValueChange = {},
                        readOnly = true,
                        enabled = false,
                        label = { Text("Email Address") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onUpdateProfile(
                                fullName,
                                profile?.avatarEmoji ?: "🌿"
                            ) { err ->
                                nameError = err
                            }
                        },
                        enabled = !uiState.isSaving,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("settings_save_personal_info_button")
                    ) {
                        Text(stringResource(R.string.action_save_changes))
                    }
                }
            }

            // 2. Account Security
            item(key = "section_account_security") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_security),
                    icon = Icons.Rounded.Security
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Authentication Provider",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Google Sign-In via Firebase Authentication",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isEmailVerified) "Verified" else "Active",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    SettingsToggleRow(
                        title = stringResource(R.string.auth_remember_me),
                        subtitle = "Automatically restore your authenticated session when launching Spendly.",
                        checked = profile?.rememberMeEnabled ?: true,
                        onCheckedChange = { enabled ->
                            onUpdateRememberMe(enabled)
                        },
                        testTag = "settings_remember_me_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_no_bank_guarantee")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Zero Banking Access Required",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Spendly never asks for or stores bank account numbers, debit/credit card numbers, UPI IDs/PINs, OTPs, or your mobile number.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3. Password Management
            item(key = "section_password_management") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_password),
                    icon = Icons.Rounded.LockReset
                ) {
                    Text(
                        text = "Your account signs in through Google via Firebase Authentication, so Spendly never stores or exposes your password. If your Firebase account also has an email/password credential linked, you can request a secure password reset email below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            if (resolvedEmail.isBlank()) {
                                onFeedbackMessage("No email address associated with this account.")
                                return@OutlinedButton
                            }
                            sendingReset = true
                            scope.launch {
                                val res = sendPasswordResetEmail(resolvedEmail)
                                sendingReset = false
                                res.fold(
                                    onSuccess = {
                                        onFeedbackMessage("Password reset link requested for $resolvedEmail.")
                                    },
                                    onFailure = { err ->
                                        onFeedbackMessage(
                                            err.localizedMessage ?: "Unable to send reset email."
                                        )
                                    }
                                )
                            }
                        },
                        enabled = !sendingReset && resolvedEmail.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("settings_send_password_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockReset,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (sendingReset) "Sending..." else "Send Password Reset Email")
                    }
                }
            }

            // 4. Notification Preferences
            item(key = "section_notifications") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_notifications),
                    icon = Icons.Rounded.NotificationsActive
                ) {
                    SettingsToggleRow(
                        title = "Expense Confirmation Alerts",
                        subtitle = "Show friendly summary banners right after logging a transaction.",
                        checked = profile?.expenseAlertsEnabled ?: true,
                        onCheckedChange = {
                            onUpdateNotificationPrefs(it, null, null, null)
                        },
                        testTag = "settings_expense_alerts_switch"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "Budget Caution Reminders",
                        subtitle = "Notify when a category drops below 25% remaining budget.",
                        checked = profile?.budgetCautionAlertsEnabled ?: true,
                        onCheckedChange = {
                            onUpdateNotificationPrefs(null, it, null, null)
                        },
                        testTag = "settings_caution_alerts_switch"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "Over-Budget Alerts",
                        subtitle = "Highlight immediately when spending exceeds a category limit.",
                        checked = profile?.overBudgetAlertsEnabled ?: true,
                        onCheckedChange = {
                            onUpdateNotificationPrefs(null, null, it, null)
                        },
                        testTag = "settings_over_budget_alerts_switch"
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsToggleRow(
                        title = "Friendly Coaching Tone",
                        subtitle = "Use encouraging, human-friendly phrasing for spending updates.",
                        checked = profile?.friendlyToneEnabled ?: true,
                        onCheckedChange = {
                            onUpdateNotificationPrefs(null, null, null, it)
                        },
                        testTag = "settings_friendly_tone_switch"
                    )
                }
            }

            // 5. Appearance Settings
            item(key = "section_appearance") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_appearance),
                    icon = Icons.Rounded.Palette
                ) {
                    Text(
                        text = "Choose how Spendly appears. Your preference is saved to your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemeModePreference.entries.forEach { mode ->
                            FilterChip(
                                selected = uiState.themeMode == mode,
                                onClick = { onUpdateThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_theme_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // 6. Account Management
            item(key = "section_account_management") {
                SettingsSectionCard(
                    title = stringResource(R.string.settings_section_account),
                    icon = Icons.Rounded.DeleteForever
                ) {
                    OutlinedButton(
                        onClick = onLoadDemoBudget,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_load_demo_button")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_load_demo))
                    }

                    OutlinedButton(
                        onClick = { showResetDataDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_reset_data_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_reset_data))
                    }

                    OutlinedButton(
                        onClick = onRequestLogout,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_logout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.auth_logout))
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (deleteError != null) {
                        Text(
                            text = deleteError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            deleteError = null
                            showDeleteAccountDialog = true
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_delete_account_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_delete_account))
                    }
                }
            }
        }
    }

    if (showResetDataDialog) {
        AlertDialog(
            onDismissRequest = { showResetDataDialog = false },
            title = { Text(stringResource(R.string.dialog_reset_title)) },
            text = { Text(stringResource(R.string.dialog_reset_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDataDialog = false
                        onResetFinancialData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_reset_data))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDataDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        var confirmationInput by remember { mutableStateOf("") }
        val isConfirmed = confirmationInput.trim().equals("DELETE", ignoreCase = false)

        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text(stringResource(R.string.dialog_delete_account_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.dialog_delete_account_message),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = confirmationInput,
                        onValueChange = { confirmationInput = it },
                        label = { Text("Type DELETE to confirm") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_confirm_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onConfirmDeleteAccount { err ->
                            deleteError = err
                        }
                    },
                    enabled = isConfirmed && !uiState.isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text(stringResource(R.string.action_delete_account))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
