package com.spendly.app.domain

import java.math.BigDecimal
import kotlin.random.Random

data class GeneratedNotificationMessage(
    val title: String,
    val body: String,
    val budgetStatus: BudgetStatus
)

object SpendlyMessageGenerator {

    private fun buildTitle(category: String, status: BudgetStatus, customIcon: String?): String {
        val emoji = SpendlyConfig.emojiForCategory(category, customIcon)
        val pool = when (status) {
            BudgetStatus.HEALTHY -> listOf(
                "$category budget update $emoji",
                "New $category expense $emoji",
                "$emoji $category spend logged"
            )
            BudgetStatus.POSITIVE -> listOf(
                "$category budget update $emoji",
                "$emoji Expense added",
                "Tracking your $category $emoji"
            )
            BudgetStatus.CAUTION -> listOf(
                "$category getting lighter $emoji",
                "Watch your $category budget 👀",
                "$category budget check $emoji"
            )
            BudgetStatus.LOW -> listOf(
                "Low $category budget ⚠️",
                "$category budget running low 😅",
                "Almost there on $category 😬"
            )
            BudgetStatus.EXCEEDED -> listOf(
                "$category budget exceeded 😅",
                "Over $category budget 🙈",
                "$category went a bit over 😬"
            )
        }
        return pool[Random.nextInt(pool.size)]
    }

    fun generateMessage(
        calc: ExpenseCalculationResult,
        recentMessages: List<String>,
        customIcon: String? = null
    ): GeneratedNotificationMessage {
        if (calc.categoryBudget.compareTo(BigDecimal.ZERO) == 0) {
            return generateNoBudgetMessage(calc.category, calc.expenseAmount, customIcon)
        }

        val e = SpendlyConfig.emojiForCategory(calc.category, customIcon)
        val amt = SpendlyConfig.formatCurrency(calc.expenseAmount)
        val rem = SpendlyConfig.formatCurrency(calc.remainingBalance)
        val total = SpendlyConfig.formatCurrency(calc.newTotalSpending)
        val over = SpendlyConfig.formatCurrency(calc.overBudgetBy)
        val pm = calc.paymentMethod.displayName
        val cat = calc.category

        val pool = when (calc.budgetStatus) {
            BudgetStatus.HEALTHY -> listOf(
                "$amt added to $cat. You still have $rem left — looking good! $e",
                "Nice! $amt logged for $cat $e Your budget still has $rem to go.",
                "Your $cat budget is cruising nicely! $amt spent, $rem remaining. $e",
                "$amt via $pm for $cat. Plenty of budget left — $rem to spare. $e",
                "Logged $amt for $cat. You're well within budget with $rem left! $e",
                "Spent $amt on $cat. Total so far: $total, and you've still got $rem. $e",
                "$e $amt added! $cat budget is healthy with $rem remaining."
            )
            BudgetStatus.POSITIVE -> listOf(
                "$amt spent on $cat. You've got $rem left this month. $e",
                "$e $amt logged for $cat. $rem still available in your budget.",
                "Noted! $amt for $cat. You're at $total total — $rem to go. $e",
                "$cat expense of $amt logged. Still going well with $rem remaining! $e",
                "$e $cat — $amt in, $rem left. You're managing well!"
            )
            BudgetStatus.CAUTION -> listOf(
                "Your $cat budget is getting a little lighter. $amt spent, $rem left. $e",
                "$amt logged for $cat. You have $rem left — maybe keep an eye on it? $e",
                "Heads up! $cat has $rem remaining after this $amt spend. $e",
                "$e $amt for $cat. Budget is in caution zone — $rem left. Worth watching!",
                "Good to track! $amt added for $cat. Only $rem remains this month. $e"
            )
            BudgetStatus.LOW -> listOf(
                "Only $rem left in your $cat budget after this $amt spend. $e",
                "Running low on $cat! $amt logged, just $rem remains. $e",
                "$e $cat budget is nearly gone — $rem left. Almost at the limit!",
                "Tight spot! $amt for $cat and only $rem left this month. 😅",
                "Your $cat budget has $rem left. This $amt brought you close to the edge! $e"
            )
            BudgetStatus.EXCEEDED -> listOf(
                "Oops! Your $cat budget is $over over. Time for a little break? $e 😅",
                "$e $amt added to $cat — and you've gone $over over budget. It happens!",
                "Your $cat budget crossed the line by $over. You've got this though! 😬",
                "Over budget on $cat by $over. Small bump — just keep tracking! $e",
                "$amt for $cat pushed the budget $over over. Every rupee tracked is a win! $e"
            )
        }

        val recentSet = recentMessages.toSet()
        val freshPool = pool.filterNot { it in recentSet }
        val chosenPool = freshPool.ifEmpty { pool }
        val chosenBody = chosenPool[Random.nextInt(chosenPool.size)]
        val chosenTitle = buildTitle(cat, calc.budgetStatus, customIcon)

        return GeneratedNotificationMessage(
            title = chosenTitle,
            body = chosenBody,
            budgetStatus = calc.budgetStatus
        )
    }

    fun generateNoBudgetMessage(
        category: String,
        expenseAmount: BigDecimal,
        customIcon: String? = null
    ): GeneratedNotificationMessage {
        val e = SpendlyConfig.emojiForCategory(category, customIcon)
        val amt = SpendlyConfig.formatCurrency(expenseAmount)
        return GeneratedNotificationMessage(
            title = "$category expense logged $e",
            body = "$amt logged for $category. $e No budget set for this category yet — add one anytime in Budgets.",
            budgetStatus = BudgetStatus.POSITIVE
        )
    }
}
