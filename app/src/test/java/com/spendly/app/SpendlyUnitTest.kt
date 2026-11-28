package com.spendly.app

import com.spendly.app.data.remote.ExpenseDoc
import com.spendly.app.data.remote.SavingsGoalDoc
import com.spendly.app.data.remote.ThemeModePreference
import com.spendly.app.data.remote.UserProfileDoc
import com.spendly.app.domain.BudgetStatus
import com.spendly.app.domain.PasswordStrength
import com.spendly.app.domain.PaymentMethod
import com.spendly.app.domain.SpendlyCalculations
import com.spendly.app.domain.SpendlyConfig
import com.spendly.app.domain.SpendlyMessageGenerator
import com.spendly.app.domain.SpendlyValidators
import com.spendly.app.domain.ValidationResult
import com.spendly.app.ui.SpendlyUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

class SpendlyUnitTest {

    @Test
    fun emailAndProfileValidationWorks() {
        assertEquals(ValidationResult.Valid, SpendlyValidators.validateEmail("user.name+1@spendly.app"))
        assertTrue(SpendlyValidators.validateEmail("invalid-email") is ValidationResult.Invalid)
        assertTrue(SpendlyValidators.validateEmail("") is ValidationResult.Invalid)

        assertEquals(ValidationResult.Valid, SpendlyValidators.validateFullName("Aarav Sharma"))
        assertTrue(SpendlyValidators.validateFullName("A") is ValidationResult.Invalid)
        assertTrue(SpendlyValidators.validateFullName("   ") is ValidationResult.Invalid)
    }

    @Test
    fun passwordStrengthEvaluatorClassifiesCorrectly() {
        assertEquals(PasswordStrength.WEAK, SpendlyValidators.evaluatePasswordStrength("abc123"))
        assertEquals(PasswordStrength.MEDIUM, SpendlyValidators.evaluatePasswordStrength("Spendly1"))
        assertEquals(PasswordStrength.STRONG, SpendlyValidators.evaluatePasswordStrength("Spendly@2026!"))
    }

    @Test
    fun expenseAndSavingsGoalValidationEnforcesBounds() {
        val today = LocalDate.now()
        assertEquals(
            ValidationResult.Valid,
            SpendlyValidators.validateExpenseInput("450.50", "Food", "UPI", today, "Lunch")
        )
        assertTrue(
            SpendlyValidators.validateExpenseInput("0", "Food", "UPI", today, "Lunch") is ValidationResult.Invalid
        )
        assertTrue(
            SpendlyValidators.validateExpenseInput("100", "Food", "UPI", today.plusDays(1), "Future")
                is ValidationResult.Invalid
        )
        assertTrue(
            SpendlyValidators.validateExpenseInput("100", "Food", "CRYPTO", today, "Invalid method")
                is ValidationResult.Invalid
        )

        assertEquals(
            ValidationResult.Valid,
            SpendlyValidators.validateSavingsGoalInput("Emergency Fund", "150000", "25000")
        )
        assertTrue(
            SpendlyValidators.validateSavingsGoalInput("", "50000", "0") is ValidationResult.Invalid
        )
        assertTrue(
            SpendlyValidators.validateSavingsGoalInput("Trip", "0", "0") is ValidationResult.Invalid
        )
    }

    @Test
    fun dashboardAndCategoryCalculationsRemainAccurate() {
        val totals = SpendlyCalculations.calculateDashboardTotals(
            totalIncome = BigDecimal("108000"),
            totalPlanned = BigDecimal("92000"),
            totalActualSpending = BigDecimal("27000")
        )
        assertEquals(BigDecimal("16000.00"), totals.plannedBalance)
        assertEquals(BigDecimal("81000.00"), totals.actualRemaining)
        assertEquals(25.0, totals.utilizationPercentage, 0.01)

        val zeroBudget = SpendlyCalculations.calculateDashboardTotals(
            totalIncome = BigDecimal.ZERO,
            totalPlanned = BigDecimal.ZERO,
            totalActualSpending = BigDecimal("500")
        )
        assertEquals(0.0, zeroBudget.utilizationPercentage, 0.001)

        val impact = SpendlyCalculations.calculateExpenseImpact(
            category = "Food",
            categoryBudget = BigDecimal("10000"),
            previousSpending = BigDecimal("9500"),
            newExpense = BigDecimal("1000"),
            paymentMethod = PaymentMethod.UPI
        )
        assertTrue(impact.isOverBudget)
        assertEquals(BigDecimal("500.00"), impact.overBudgetBy)
        assertEquals(BudgetStatus.EXCEEDED, impact.budgetStatus)
    }

    @Test
    fun paymentTotalsAndMessageRepetitionAvoidanceWork() {
        val paymentTotals = SpendlyCalculations.calculatePaymentMethodTotals(
            listOf(
                "UPI" to BigDecimal("1200.50"),
                "CASH" to BigDecimal("300.00"),
                "CARD" to BigDecimal("2499.50"),
                "UPI" to BigDecimal("500.00")
            )
        )
        assertEquals(BigDecimal("1700.50"), paymentTotals.upiTotal)
        assertEquals(BigDecimal("300.00"), paymentTotals.cashTotal)
        assertEquals(BigDecimal("2499.50"), paymentTotals.cardTotal)
        assertEquals(BigDecimal("4500.00"), paymentTotals.grandTotal)

        val calc = SpendlyCalculations.calculateExpenseImpact(
            category = "Groceries",
            categoryBudget = BigDecimal("15000"),
            previousSpending = BigDecimal("1000"),
            newExpense = BigDecimal("500"),
            paymentMethod = PaymentMethod.UPI
        )
        val first = SpendlyMessageGenerator.generateMessage(calc, emptyList(), "🛒")
        val second = SpendlyMessageGenerator.generateMessage(calc, listOf(first.body), "🛒")
        assertNotEquals(first.body, second.body)
    }

    @Test
    fun uiStateFiltersAndSavingsAggregationsAreConsistent() {
        val state = SpendlyUiState(
            selectedMonth = YearMonth.of(2026, 11),
            userProfile = UserProfileDoc(themeMode = ThemeModePreference.DARK.name),
            expenses = listOf(
                ExpenseDoc(
                    id = "1",
                    amount = "450.00",
                    categoryId = "cat_food",
                    categoryName = "Food",
                    paymentMethod = "UPI",
                    expenseDate = "2026-11-10",
                    month = "2026-11",
                    description = "Team Lunch",
                    merchant = "Cafe Verde"
                ),
                ExpenseDoc(
                    id = "2",
                    amount = "1200.00",
                    categoryId = "cat_travel",
                    categoryName = "Travel",
                    paymentMethod = "CARD",
                    expenseDate = "2026-11-11",
                    month = "2026-11",
                    description = "Metro Pass"
                )
            ),
            savingsGoals = listOf(
                SavingsGoalDoc(id = "g1", name = "Emergency", targetAmount = "100000.00", savedAmount = "40000.00"),
                SavingsGoalDoc(id = "g2", name = "Travel", targetAmount = "50000.00", savedAmount = "15000.00")
            ),
            filterPaymentMethod = PaymentMethod.UPI,
            searchQuery = "cafe"
        )

        assertEquals(11, state.selectedMonthNumber)
        assertEquals(2026, state.selectedYear)
        assertEquals(ThemeModePreference.DARK, state.themeMode)
        assertEquals(1, state.filteredExpenses.size)
        assertEquals("1", state.filteredExpenses.first().id)
        assertEquals(BigDecimal("150000.00"), state.totalSavingsTarget)
        assertEquals(BigDecimal("55000.00"), state.totalSavingsSaved)
        assertEquals(15, SpendlyConfig.REAL_WORLD_SEED_CATEGORIES.size)
    }
}
