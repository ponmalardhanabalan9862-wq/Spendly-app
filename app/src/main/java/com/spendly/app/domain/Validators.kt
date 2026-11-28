package com.spendly.app.domain

import java.math.BigDecimal
import java.time.LocalDate

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

enum class PasswordStrength(val label: String, val score: Float) {
    WEAK("Weak", 0.33f),
    MEDIUM("Good", 0.66f),
    STRONG("Strong", 1.0f)
}

object SpendlyValidators {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    fun validateEmail(rawEmail: String): ValidationResult {
        val trimmed = rawEmail.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Please enter your email address.")
        }
        if (trimmed.length > 120 || !EMAIL_REGEX.matches(trimmed)) {
            return ValidationResult.Invalid("Please enter a valid email address.")
        }
        return ValidationResult.Valid
    }

    fun validateFullName(name: String): ValidationResult {
        val trimmed = name.trim()
        if (trimmed.length < 2) {
            return ValidationResult.Invalid("Full name must be at least 2 characters.")
        }
        if (trimmed.length > 80) {
            return ValidationResult.Invalid("Full name must be 80 characters or fewer.")
        }
        return ValidationResult.Valid
    }

    fun evaluatePasswordStrength(password: String): PasswordStrength {
        var score = 0
        if (password.length >= 8) score++
        if (password.any { it.isUpperCase() } && password.any { it.isLowerCase() }) score++
        if (password.any { it.isDigit() }) score++
        if (password.any { !it.isLetterOrDigit() }) score++
        return when {
            score >= 4 && password.length >= 10 -> PasswordStrength.STRONG
            score >= 2 && password.length >= 8 -> PasswordStrength.MEDIUM
            else -> PasswordStrength.WEAK
        }
    }

    fun validateAmount(rawValue: String): ValidationResult {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Please enter an amount.")
        }
        val parsed = trimmed.toBigDecimalOrNull()
            ?: return ValidationResult.Invalid("Amount must be a valid number.")
        if (parsed <= BigDecimal.ZERO) {
            return ValidationResult.Invalid("Amount must be greater than zero.")
        }
        if (parsed > SpendlyConfig.MAX_EXPENSE_AMOUNT) {
            return ValidationResult.Invalid("Amount seems unusually large. Please check the value.")
        }
        return ValidationResult.Valid
    }

    fun validatePlannedAmount(rawValue: String): ValidationResult {
        val trimmed = rawValue.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Please enter a budget amount.")
        }
        val parsed = trimmed.toBigDecimalOrNull()
            ?: return ValidationResult.Invalid("Budget amount must be a valid number.")
        if (parsed < BigDecimal.ZERO) {
            return ValidationResult.Invalid("Planned amount cannot be negative.")
        }
        if (parsed > SpendlyConfig.MAX_EXPENSE_AMOUNT) {
            return ValidationResult.Invalid("Planned amount seems unusually large.")
        }
        return ValidationResult.Valid
    }

    fun validateCategoryName(name: String): ValidationResult {
        val stripped = name.trim()
        if (stripped.isEmpty()) {
            return ValidationResult.Invalid("Category name must not be blank.")
        }
        if (stripped.length > 50) {
            return ValidationResult.Invalid("Category name must be 50 characters or fewer.")
        }
        return ValidationResult.Valid
    }

    fun validatePaymentMethod(method: String): ValidationResult {
        if (PaymentMethod.fromCode(method) == null) {
            return ValidationResult.Invalid("Please select Cash, UPI, or Card.")
        }
        return ValidationResult.Valid
    }

    fun validateExpenseDate(date: LocalDate): ValidationResult {
        if (date.isAfter(LocalDate.now())) {
            return ValidationResult.Invalid("Expense date cannot be in the future.")
        }
        return ValidationResult.Valid
    }

    fun validateExpenseInput(
        rawAmount: String,
        categoryName: String,
        paymentMethod: String,
        expenseDate: LocalDate,
        description: String
    ): ValidationResult {
        val checks = listOf(
            validateAmount(rawAmount),
            validateCategoryName(categoryName),
            validatePaymentMethod(paymentMethod),
            validateExpenseDate(expenseDate),
            when {
                description.trim().isEmpty() -> ValidationResult.Invalid("Description must not be blank.")
                description.trim().length > 160 -> ValidationResult.Invalid("Description must be 160 characters or fewer.")
                else -> ValidationResult.Valid
            }
        )
        return checks.firstOrNull { it is ValidationResult.Invalid } ?: ValidationResult.Valid
    }

    fun validateSavingsGoalInput(
        name: String,
        rawTargetAmount: String,
        rawSavedAmount: String
    ): ValidationResult {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return ValidationResult.Invalid("Goal name must not be blank.")
        }
        if (trimmed.length > 80) {
            return ValidationResult.Invalid("Goal name must be 80 characters or fewer.")
        }
        val targetCheck = validateAmount(rawTargetAmount)
        if (targetCheck is ValidationResult.Invalid) {
            return ValidationResult.Invalid("Target amount: ${targetCheck.message}")
        }
        val savedCheck = validatePlannedAmount(rawSavedAmount.ifBlank { "0" })
        if (savedCheck is ValidationResult.Invalid) {
            return ValidationResult.Invalid("Saved amount: ${savedCheck.message}")
        }
        return ValidationResult.Valid
    }
}
