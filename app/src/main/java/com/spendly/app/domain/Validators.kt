package com.spendly.app.domain

import java.math.BigDecimal
import java.time.LocalDate

sealed interface ValidationResult {
    data object Valid : ValidationResult
    data class Invalid(val message: String) : ValidationResult
}

object SpendlyValidators {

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
            if (description.trim().isEmpty()) {
                ValidationResult.Invalid("Description must not be blank.")
            } else {
                ValidationResult.Valid
            }
        )
        return checks.firstOrNull { it is ValidationResult.Invalid } ?: ValidationResult.Valid
    }
}
