# Spendly API — Data Flow Reference

How each request travels from client → route → service → store → JSON response.

---

## Serialization Rules (applies to every endpoint)

| Type | Wire format | Example |
|------|-------------|---------|
| `Decimal` | String | `"1800.50"` |
| `datetime` | ISO 8601 with UTC offset | `"2026-10-20T08:32:08.468263+00:00"` |
| `date` | ISO 8601 date | `"2026-10-20"` |
| `PaymentMethod` enum | Uppercase string | `"UPI"` |
| `bool` | JSON boolean | `true` / `false` |

**Why strings for Decimal?** `Decimal("1800.50")` → `float` can produce `1800.4999999...`. Keeping it as `"1800.50"` preserves exact precision. Flutter parses with `Decimal.parse(amountString)`.

**How it works:** `main.py` registers `SpendlyJSONResponse` as `default_response_class`. This custom `JSONResponse` subclass uses `SpendlyJSONEncoder` (a `json.JSONEncoder` subclass) that converts any `Decimal` to `str`. Every route in the app gets this automatically — no per-route handling needed.

```python
# main.py
class SpendlyJSONEncoder(json.JSONEncoder):
    def default(self, obj):
        if isinstance(obj, Decimal):
            return str(obj)
        return super().default(obj)

app = FastAPI(..., default_response_class=SpendlyJSONResponse)
```

---

## POST /categories

**Route:** `backend/app/routes/categories.py`  
**Service:** `budget_service.create_category()`  
**Store:** `local_store.save_category()`

### Request body
```json
{
  "name": "Groceries",
  "description": "Weekly shopping",
  "icon": "🛒",
  "is_custom": true
}
```

### Flow
1. Pydantic validates `CategoryCreate` (name non-blank, max 50 chars)
2. `budget_service.create_category()` checks for duplicate names (case-insensitive)
3. Builds record dict with `uuid4()` ID and `datetime.now(timezone.utc)` timestamps
4. `store.save_category()` persists to `users/{userId}/categories/`
5. Route wraps in `Category(**record)` and FastAPI serializes

### Response — 201 Created
```json
{
  "id": "f47ac10b-58cc-4372-a567-0e02b2c3d479",
  "user_id": "demo-user-001",
  "name": "Groceries",
  "description": "Weekly shopping",
  "icon": "🛒",
  "is_custom": true,
  "is_active": true,
  "created_at": "2026-10-20T08:32:08.468263+00:00",
  "updated_at": "2026-10-20T08:32:08.468263+00:00"
}
```

> **Flutter note:** `created_at` and `updated_at` are always ISO 8601 strings with `+00:00`. Parse with `DateTime.parse(s)`.

---

## POST /expenses

**Route:** `backend/app/routes/expenses.py`  
**Service:** `expense_service.create_expense()`  
**Calculation:** `calculations.calculate_expense_impact()`  
**Store:** `local_store.save_expense()`

### Request body
```json
{
  "amount": "350.50",
  "category_id": "cat-uuid-here",
  "category_name": "Food",
  "payment_method": "UPI",
  "expense_date": "2026-10-20",
  "description": "Lunch",
  "notes": "With team",
  "merchant": "Saravana Bhavan",
  "tags": ["lunch", "work"]
}
```

### Flow (spec-mandated order)
1. `ExpenseCreate` validates amount > 0, description non-blank, payment method enum
2. Route fetches `category_budget` from store for the month
3. `expense_service.create_expense()`:
   - Validates inputs via `validators.validate_expense_input()`
   - Fetches `previous_spending` for this category+month from store
   - Calls `calculate_expense_impact()` → `ExpenseCalculationResult` dataclass
   - Builds expense record dict, saves to store
   - Calls `message_service.generate_message()` with calculated values
   - Saves message to history (deduplication for future notifications)
4. Route calls `notification_service.send_expense_notification()` (non-blocking — failure never rolls back the expense)
5. Returns composite response dict

### Response — 201 Created
```json
{
  "success": true,
  "expense": {
    "id": "e79cbaf5-e97e-4d60-8afc-007debd6bf03",
    "user_id": "demo-user-001",
    "amount": "350.50",
    "category_id": "cat-uuid-here",
    "category_name": "Food",
    "payment_method": "UPI",
    "expense_date": "2026-10-20",
    "month": "2026-10",
    "description": "Lunch",
    "notes": "With team",
    "merchant": "Saravana Bhavan",
    "tags": ["lunch", "work"],
    "created_at": "2026-10-20T08:32:08.468263+00:00",
    "updated_at": "2026-10-20T08:32:08.468263+00:00"
  },
  "calculation": {
    "category": "Food",
    "expense_amount": "350.50",
    "previous_spending": "500.00",
    "new_total_spending": "850.50",
    "category_budget": "3000.00",
    "remaining_balance": "2149.50",
    "remaining_percentage": 71.65,
    "budget_status": "HEALTHY",
    "payment_method": "UPI",
    "is_over_budget": false,
    "over_budget_by": "0.00"
  },
  "notification": {
    "title": "Food — ₹350.50",
    "message": "₹2149.50 left in Food budget (71.65% remaining). Keep it up! 🌟"
  }
}
```

> **Flutter note:** All monetary values in `calculation` are strings. `remaining_percentage` is a `float`. `budget_status` is one of: `HEALTHY`, `POSITIVE`, `CAUTION`, `LOW`, `EXCEEDED`.

---

## GET /expenses

**Route:** `backend/app/routes/expenses.py`  
**Service:** `expense_service.get_expenses()`

### Query parameters
| Param | Type | Description |
|-------|------|-------------|
| `month` | `string` | Filter by `YYYY-MM`, e.g. `2026-10` |
| `category_id` | `string` | Filter by category UUID |
| `payment_method` | `CASH\|UPI\|CARD` | Filter by payment method |

### Response — 200 OK
```json
{
  "success": true,
  "count": 2,
  "expenses": [
    {
      "id": "...",
      "amount": "350.50",
      "category_name": "Food",
      "payment_method": "UPI",
      "expense_date": "2026-10-20",
      "month": "2026-10",
      "description": "Lunch",
      "created_at": "2026-10-20T08:32:08.468263+00:00",
      "updated_at": "2026-10-20T08:32:08.468263+00:00"
    }
  ]
}
```

---

## DELETE /expenses/{expense_id}

**Route:** `backend/app/routes/expenses.py`  
**Service:** `expense_service.delete_expense()`  
**Calculation:** `calculations.calculate_delete_impact()`  
**Response model:** `DeleteResult`

### Flow
1. Route fetches the expense (raises 404 if not found)
2. Looks up the category budget for recalculation
3. `expense_service.delete_expense()`:
   - Fetches `current_category_spending` from store
   - Calls `calculate_delete_impact()` → `{new_spending, new_remaining}`
   - Deletes the record from store
4. Route constructs `DeleteResult` with `Decimal` values

### Response — 200 OK
```json
{
  "deleted_expense_id": "e79cbaf5-e97e-4d60-8afc-007debd6bf03",
  "new_spending": "500.00",
  "new_remaining": "2500.00"
}
```

> **Flutter note:** `new_spending` and `new_remaining` are strings. Use these to update the category balance in the UI without a separate API call.

---

## GET /dashboard/{month}

**Route:** `backend/app/routes/dashboard.py`  
**Service:** `budget_service.get_full_month_summary()` + `expense_service.get_payment_method_summary()`  
**Response model:** `DashboardSummary`

### Flow
1. `validate_month_format(month)` — rejects anything not `YYYY-MM`
2. `budget_service.get_full_month_summary()`:
   - Fetches monthly budget record (income)
   - Sums all category planned amounts
   - Sums all expense amounts for the month
   - Calls `calculate_dashboard_totals()` → top-level numbers
   - Iterates all categories → calls `get_category_spending_summary()` for each
   - Only includes categories that have a budget or at least one expense
3. Route fetches last 10 expenses for `recent_expenses`
4. Route builds `PaymentMethodSummary` from `get_payment_method_summary()`
5. Returns `DashboardSummary(**summary, recent_expenses=..., payment_method_summary=...)`

### Response — 200 OK
```json
{
  "month": "2026-10",
  "total_income": "108000.00",
  "total_planned": "98500.00",
  "planned_balance": "9500.00",
  "total_actual_spending": "45000.00",
  "actual_remaining": "63000.00",
  "utilization_percentage": 41.67,
  "expense_count": 23,
  "category_summaries": [
    {
      "category_id": "cat-uuid",
      "category_name": "Food",
      "icon": "🍜",
      "planned_amount": "3000.00",
      "actual_spending": "850.50",
      "remaining_balance": "2149.50",
      "remaining_percentage": 71.65,
      "budget_status": "HEALTHY",
      "is_over_budget": false,
      "over_budget_by": "0.00",
      "expense_count": 5
    }
  ],
  "payment_method_summary": {
    "month": "2026-10",
    "cash_total": "5000.00",
    "upi_total": "35000.00",
    "card_total": "5000.00",
    "breakdown": {
      "CASH": "5000.00",
      "UPI": "35000.00",
      "CARD": "5000.00"
    }
  },
  "recent_expenses": [
    {
      "id": "...",
      "amount": "350.50",
      "category_name": "Food",
      "payment_method": "UPI",
      "expense_date": "2026-10-20",
      "created_at": "2026-10-20T08:32:08.468263+00:00",
      "updated_at": "2026-10-20T08:32:08.468263+00:00"
    }
  ]
}
```

> **Flutter note:** All `Decimal` fields are strings. `utilization_percentage` and `remaining_percentage` are `float`. `budget_status` values map to UI colours in your app.

---

## Budget status → UI colour mapping

| Status | Remaining % | Suggested colour |
|--------|-------------|-----------------|
| `HEALTHY` | > 75% | Green |
| `POSITIVE` | > 50% | Light green |
| `CAUTION` | > 25% | Yellow / amber |
| `LOW` | ≥ 0% | Orange |
| `EXCEEDED` | < 0% | Red |

Thresholds are defined in `backend/app/config.py` under `BUDGET_THRESHOLDS`.

---

## POST /users/seed

Loads the full real-world budget from spec section 93 — useful for local development and demos.

```
Monthly income:  ₹1,08,000
Categories (15): Rent, EB, Non-Veg, Vegetables, Fruits, Groceries, Cylinder,
                 Car Petrol, Milk, Amma, Bike Petrol, Entertainment,
                 Kovil, Medicine, Gold
Total planned:   ₹98,500
Planned balance: ₹9,500
```

### Response — 200 OK
```json
{
  "success": true,
  "message": "Demo data seeded successfully.",
  "data": {
    "month": "2026-11",
    "categories_created": 15,
    "total_income": "108000.00",
    "total_planned": "98500.00"
  }
}
```

---

## Error responses

All errors follow a consistent shape regardless of the error type:

```json
{
  "success": false,
  "message": "A category named 'Groceries' already exists. Please choose a different name."
}
```

| HTTP status | Cause |
|-------------|-------|
| 400 | Validation failure (bad input, duplicate name, invalid format) |
| 403 | Permission denied (accessing another user's data) |
| 404 | Resource not found |
| 500 | Unexpected server error (message is generic — stack trace is never exposed) |

---

## Authentication

Every route (except `GET /` and `GET /health`) requires a Firebase ID token in the `Authorization` header:

```
Authorization: Bearer <firebase-id-token>
```

The `get_current_user` dependency in `app/core/auth.py` verifies the token and returns the `user_id`. In local development with `USE_FIRESTORE=false`, auth is bypassed and `user_id` defaults to `"demo-user-001"`.
