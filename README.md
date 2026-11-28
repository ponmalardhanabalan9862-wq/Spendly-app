# Spendly — Monthly Expense Tracker (Android)

**Spendly** is a native Android personal finance application built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, and **Room**. It ports Spendly's financial calculation engine, input validation, dynamic friendly notification generator, monthly budget isolation, and real-world demo seeder to Android.

## Key Features

- **Monthly Dashboard**: View monthly income, total spent, remaining budget, utilization percentage, unallocated balance, payment method breakdown (`UPI`, `Cash`, `Card`), category progress bars, and recent expenses.
- **Exact Financial Engine**: Uses `BigDecimal` arithmetic for all balances, percentages, and budget statuses (`Healthy`, `On Track`, `Caution`, `Low`, `Over Budget`) with zero-budget safety.
- **Expense Tracking & History**: Quickly add, edit, and delete expenses (with confirmation dialog and duplicate-submit protection). Filter history by month, category, payment method, or search query, grouped by date.
- **Friendly Spending Updates**: Context-aware, varied notification messages generated after every expense while avoiding recent repetition (last 10 messages persisted in Room).
- **Budget & Category Setup**: Configure monthly income, per-category allocations, custom categories with emojis, copy budgets from the previous month, load the real-world ₹1,08,000 demo budget (15 categories), or reset all local data.
- **Month Isolation & Summaries**: Each month (`YYYY-MM`) tracks its own budgets and expenses independently, with a Monthly Summaries overview on the Updates tab.
