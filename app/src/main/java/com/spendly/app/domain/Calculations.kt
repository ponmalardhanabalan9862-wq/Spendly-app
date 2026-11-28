package com.spendly.app.domain

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

data class ExpenseCalculationResult(
    val category: String,
    val expenseAmount: BigDecimal,
    val previousSpending: BigDecimal,
    val newTotalSpending: BigDecimal,
    val categoryBudget: BigDecimal,
    val remainingBalance: BigDecimal,
    val remainingPercentage: Double,
    val budgetStatus: BudgetStatus,
    val paymentMethod: PaymentMethod,
    val isOverBudget: Boolean,
    val overBudgetBy: BigDecimal
)

data class CategorySummary(
    val categoryId: String,
    val categoryName: String,
    val icon: String,
    val plannedAmount: BigDecimal,
    val actualSpending: BigDecimal,
    val remainingBalance: BigDecimal,
    val remainingPercentage: Double,
    val budgetStatus: BudgetStatus,
    val isOverBudget: Boolean,
    val overBudgetBy: BigDecimal,
    val expenseCount: Int
)

data class DashboardTotals(
    val totalIncome: BigDecimal,
    val totalPlanned: BigDecimal,
    val plannedBalance: BigDecimal,
    val totalActualSpending: BigDecimal,
    val actualRemaining: BigDecimal,
    val utilizationPercentage: Double
)

data class PaymentMethodTotals(
    val cashTotal: BigDecimal,
    val upiTotal: BigDecimal,
    val cardTotal: BigDecimal
) {
    val grandTotal: BigDecimal get() = cashTotal + upiTotal + cardTotal
}

object SpendlyCalculations {
    private val HUNDRED = BigDecimal("100")
    private val MONTH_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM")

    fun toDecimal(value: String): BigDecimal =
        BigDecimal(value.trim()).setScale(2, RoundingMode.HALF_UP)

    fun toDecimal(value: BigDecimal): BigDecimal =
        value.setScale(2, RoundingMode.HALF_UP)

    fun determineBudgetStatus(remainingPercentage: Double): BudgetStatus = when {
        remainingPercentage > SpendlyConfig.THRESHOLD_HEALTHY -> BudgetStatus.HEALTHY
        remainingPercentage > SpendlyConfig.THRESHOLD_POSITIVE -> BudgetStatus.POSITIVE
        remainingPercentage > SpendlyConfig.THRESHOLD_CAUTION -> BudgetStatus.CAUTION
        remainingPercentage >= SpendlyConfig.THRESHOLD_LOW -> BudgetStatus.LOW
        else -> BudgetStatus.EXCEEDED
    }

    fun calculateRemainingPercentage(
        remainingBalance: BigDecimal,
        categoryBudget: BigDecimal
    ): Double {
        if (categoryBudget.compareTo(BigDecimal.ZERO) == 0) {
            return 0.0
        }
        return remainingBalance
            .divide(categoryBudget, 6, RoundingMode.HALF_UP)
            .multiply(HUNDRED)
            .setScale(2, RoundingMode.HALF_UP)
            .toDouble()
    }

    fun calculateExpenseImpact(
        category: String,
        categoryBudget: BigDecimal,
        previousSpending: BigDecimal,
        newExpense: BigDecimal,
        paymentMethod: PaymentMethod
    ): ExpenseCalculationResult {
        val budget = toDecimal(categoryBudget)
        val previous = toDecimal(previousSpending)
        val expense = toDecimal(newExpense)

        require(expense > BigDecimal.ZERO) {
            "Expense amount must be greater than zero."
        }

        val newTotal = toDecimal(previous + expense)
        val remaining = toDecimal(budget - newTotal)
        val pct = calculateRemainingPercentage(remaining, budget)
        val status = determineBudgetStatus(pct)
        val isOver = remaining < BigDecimal.ZERO
        val overBy = if (isOver) toDecimal(remaining.abs()) else BigDecimal.ZERO.setScale(2)

        return ExpenseCalculationResult(
            category = category,
            expenseAmount = expense,
            previousSpending = previous,
            newTotalSpending = newTotal,
            categoryBudget = budget,
            remainingBalance = remaining,
            remainingPercentage = pct,
            budgetStatus = status,
            paymentMethod = paymentMethod,
            isOverBudget = isOver,
            overBudgetBy = overBy
        )
    }

    fun calculateCategorySummary(
        categoryId: String,
        categoryName: String,
        plannedAmount: BigDecimal,
        actualSpending: BigDecimal,
        expenseCount: Int,
        icon: String
    ): CategorySummary {
        val planned = toDecimal(plannedAmount)
        val actual = toDecimal(actualSpending)
        val remaining = toDecimal(planned - actual)
        val pct = calculateRemainingPercentage(remaining, planned)
        val status = if (planned.compareTo(BigDecimal.ZERO) == 0 && actual > BigDecimal.ZERO) {
            BudgetStatus.EXCEEDED
        } else {
            determineBudgetStatus(pct)
        }
        val isOver = remaining < BigDecimal.ZERO
        val overBy = if (isOver) toDecimal(remaining.abs()) else BigDecimal.ZERO.setScale(2)

        return CategorySummary(
            categoryId = categoryId,
            categoryName = categoryName,
            icon = icon,
            plannedAmount = planned,
            actualSpending = actual,
            remainingBalance = remaining,
            remainingPercentage = pct,
            budgetStatus = status,
            isOverBudget = isOver,
            overBudgetBy = overBy,
            expenseCount = expenseCount
        )
    }

    fun calculateDashboardTotals(
        totalIncome: BigDecimal,
        totalPlanned: BigDecimal,
        totalActualSpending: BigDecimal
    ): DashboardTotals {
        val income = toDecimal(totalIncome)
        val planned = toDecimal(totalPlanned)
        val actual = toDecimal(totalActualSpending)

        val plannedBalance = toDecimal(income - planned)
        val actualRemaining = toDecimal(income - actual)

        val utilizationPct = if (income.compareTo(BigDecimal.ZERO) == 0) {
            0.0
        } else {
            actual
                .divide(income, 6, RoundingMode.HALF_UP)
                .multiply(HUNDRED)
                .setScale(2, RoundingMode.HALF_UP)
                .toDouble()
        }

        return DashboardTotals(
            totalIncome = income,
            totalPlanned = planned,
            plannedBalance = plannedBalance,
            totalActualSpending = actual,
            actualRemaining = actualRemaining,
            utilizationPercentage = utilizationPct
        )
    }

    fun calculatePaymentMethodTotals(
        expenses: List<Pair<String, BigDecimal>>
    ): PaymentMethodTotals {
        var cash = BigDecimal.ZERO.setScale(2)
        var upi = BigDecimal.ZERO.setScale(2)
        var card = BigDecimal.ZERO.setScale(2)

        for ((method, amount) in expenses) {
            when (PaymentMethod.fromCode(method)) {
                PaymentMethod.CASH -> cash += toDecimal(amount)
                PaymentMethod.UPI -> upi += toDecimal(amount)
                PaymentMethod.CARD -> card += toDecimal(amount)
                null -> Unit
            }
        }

        return PaymentMethodTotals(
            cashTotal = toDecimal(cash),
            upiTotal = toDecimal(upi),
            cardTotal = toDecimal(card)
        )
    }

    fun getMonthKey(date: LocalDate): String = date.format(MONTH_FORMATTER)
}
