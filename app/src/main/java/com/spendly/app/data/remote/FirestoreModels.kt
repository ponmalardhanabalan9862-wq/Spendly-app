package com.spendly.app.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeModePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(raw: String?): ThemeModePreference =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val avatarEmoji: String = "🌿",
    val themeMode: String = ThemeModePreference.SYSTEM.name,
    val expenseAlertsEnabled: Boolean = true,
    val budgetCautionAlertsEnabled: Boolean = true,
    val overBudgetAlertsEnabled: Boolean = true,
    val friendlyToneEnabled: Boolean = true,
    val rememberMeEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedThemeMode: ThemeModePreference
        get() = ThemeModePreference.fromName(themeMode)
}

@Keep
@IgnoreExtraProperties
data class CategoryDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val icon: String = "💸",
    val description: String? = null,
    val custom: Boolean = false,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MonthlyBudgetDoc(
    @DocumentId val id: String = "",
    val month: String = "",
    val totalIncome: String = "0.00",
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CategoryBudgetDoc(
    @DocumentId val id: String = "",
    val categoryId: String = "",
    val categoryName: String = "",
    val month: String = "",
    val plannedAmount: String = "0.00",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseDoc(
    @DocumentId val id: String = "",
    val amount: String = "0.00",
    val categoryId: String = "",
    val categoryName: String = "",
    val paymentMethod: String = "UPI",
    val expenseDate: String = "",
    val month: String = "",
    val description: String = "",
    val merchant: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavingsGoalDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val icon: String = "🎯",
    val targetAmount: String = "0.00",
    val savedAmount: String = "0.00",
    val targetMonth: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageHistoryDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val categoryName: String = "",
    val budgetStatus: String = "POSITIVE",
    @ServerTimestamp val createdAt: Timestamp? = null
)
