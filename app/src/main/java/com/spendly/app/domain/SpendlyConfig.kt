package com.spendly.app.domain

import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

enum class BudgetStatus(val label: String) {
    HEALTHY("Healthy"),
    POSITIVE("On Track"),
    CAUTION("Caution"),
    LOW("Low"),
    EXCEEDED("Over Budget")
}

enum class PaymentMethod(val code: String, val displayName: String) {
    UPI("UPI", "UPI"),
    CASH("CASH", "Cash"),
    CARD("CARD", "Card");

    companion object {
        fun fromCode(value: String): PaymentMethod? =
            entries.firstOrNull { it.code.equals(value.trim(), ignoreCase = true) }
    }
}

object SpendlyConfig {
    const val CURRENCY_SYMBOL = "₹"
    const val CURRENCY_CODE = "INR"

    // Configurable budget status thresholds (minimum remaining percentage)
    const val THRESHOLD_HEALTHY = 75.0
    const val THRESHOLD_POSITIVE = 50.0
    const val THRESHOLD_CAUTION = 25.0
    const val THRESHOLD_LOW = 0.0

    const val MESSAGE_HISTORY_SIZE = 10
    val MAX_EXPENSE_AMOUNT = BigDecimal("10000000")

    val DEFAULT_CATEGORIES: List<Pair<String, String>> = listOf(
        "Food" to "🍜",
        "Transport" to "🚗",
        "Shopping" to "🛍️",
        "Entertainment" to "🎬",
        "Bills" to "📄",
        "Healthcare" to "💊",
        "Education" to "📚",
        "Groceries" to "🛒",
        "Travel" to "✈️",
        "Other" to "📌",
    )

    // Real-world demo seed from Spendly specification section 93
    val REAL_WORLD_SEED_INCOME = BigDecimal("108000.00")
    val REAL_WORLD_SEED_CATEGORIES: List<Triple<String, BigDecimal, String>> = listOf(
        Triple("Rent", BigDecimal("23200.00"), "🏠"),
        Triple("EB", BigDecimal("7000.00"), "💡"),
        Triple("Non-Veg", BigDecimal("3000.00"), "🍗"),
        Triple("Vegetables", BigDecimal("5000.00"), "🥦"),
        Triple("Fruits", BigDecimal("3000.00"), "🍎"),
        Triple("Groceries", BigDecimal("5000.00"), "🛒"),
        Triple("Cylinder", BigDecimal("1300.00"), "🔥"),
        Triple("Car Petrol", BigDecimal("5000.00"), "⛽"),
        Triple("Milk", BigDecimal("5000.00"), "🥛"),
        Triple("Amma", BigDecimal("15000.00"), "❤️"),
        Triple("Bike Petrol", BigDecimal("6000.00"), "🛵"),
        Triple("Entertainment", BigDecimal("3000.00"), "🎬"),
        Triple("Kovil", BigDecimal("3000.00"), "🙏"),
        Triple("Medicine", BigDecimal("4000.00"), "💊"),
        Triple("Gold", BigDecimal("10000.00"), "✨"),
    )

    val CATEGORY_EMOJI: Map<String, String> = mapOf(
        "food" to "🍜",
        "groceries" to "🛒",
        "vegetables" to "🥦",
        "fruits" to "🍎",
        "non-veg" to "🍗",
        "milk" to "🥛",
        "transport" to "🚗",
        "car petrol" to "⛽",
        "bike petrol" to "🛵",
        "shopping" to "🛍️",
        "entertainment" to "🎬",
        "bills" to "📄",
        "eb" to "💡",
        "cylinder" to "🔥",
        "healthcare" to "💊",
        "medicine" to "💊",
        "education" to "📚",
        "travel" to "✈️",
        "rent" to "🏠",
        "amma" to "❤️",
        "kovil" to "🙏",
        "gold" to "✨",
        "subscriptions" to "📱",
        "fitness" to "💪",
        "coffee" to "☕",
        "other" to "📌",
    )

    const val DEFAULT_EMOJI = "💸"

    fun emojiForCategory(name: String, customIcon: String? = null): String {
        if (!customIcon.isNullOrBlank()) return customIcon
        return CATEGORY_EMOJI[name.trim().lowercase()] ?: DEFAULT_EMOJI
    }

    fun formatCurrency(amount: BigDecimal, showDecimalsWhenWhole: Boolean = false): String {
        val isNegative = amount < BigDecimal.ZERO
        val absValue = amount.abs()
        val hasFraction = absValue.remainder(BigDecimal.ONE).compareTo(BigDecimal.ZERO) != 0
        val formatter = NumberFormat.getNumberInstance(Locale.Builder().setLanguage("en").setRegion("IN").build()).apply {
            minimumFractionDigits = if (showDecimalsWhenWhole || hasFraction) 2 else 0
            maximumFractionDigits = 2
        }
        val formatted = formatter.format(absValue)
        return if (isNegative) "-$CURRENCY_SYMBOL$formatted" else "$CURRENCY_SYMBOL$formatted"
    }
}
