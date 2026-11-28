# Spendly — Start Here

Quick reference for running, testing, and understanding the backend.

---

## Run the server

```powershell
cd "E:\Python\Project\Spendly\backend"
uvicorn app.main:app --reload
```

Then open:
- **Swagger UI:** http://127.0.0.1:8000/docs
- **ReDoc:** http://127.0.0.1:8000/redoc

The server starts in local mode (`USE_FIRESTORE=false`). Data is in-memory and
resets on restart. No Firebase setup needed for local development.

---

## Load demo data

After the server is running, seed the full real-world budget from spec section 93:

```
POST http://127.0.0.1:8000/users/seed
```

This creates:
- Monthly income: ₹1,08,000
- 15 categories (Rent, Food, Groceries, Petrol, etc.)
- Total planned budget: ₹98,500

Then view the dashboard:
```
GET http://127.0.0.1:8000/dashboard/2026-11
```

---

## Run tests

```powershell
cd "E:\Python\Project\Spendly\backend"
python -m pytest tests/ -v
```

Expected: **114 tests, all passing.**

Run with deprecation warnings as errors (Python 3.14 compliance check):
```powershell
python -W error::DeprecationWarning -m pytest tests/ -q
```

Expected: **114 passed, zero warnings.**

---

## Project structure

```
Spendly/
├── START_HERE.md                    ← this file
├── API_DATA_FLOW.md                 ← endpoint shapes and JSON examples
├── DATETIME_FIXES.md                ← datetime deprecation fix details
├── FILES_CHANGED.md                 ← audit change log (file by file)
├── CONVERSATION_SUMMARY.md          ← full audit issue list and fixes
├── CHANGELOG.md                     ← full development history
├── README.md                        ← project overview and setup
└── backend/
    ├── pytest.ini                   ← test config
    ├── requirements.txt
    ├── .env.example
    └── app/
        ├── main.py                  ← FastAPI app, SpendlyJSONEncoder, CORS
        ├── config.py                ← budget thresholds, payment methods, constants
        ├── core/
        │   └── auth.py              ← Firebase token verification (get_current_user)
        ├── db/
        │   ├── store.py             ← get_store() — auto-selects local or Firestore
        │   └── local_store.py       ← in-memory store for local development
        ├── models/
        │   ├── category.py          ← Category, CategoryCreate, CategoryUpdate
        │   ├── budget.py            ← MonthlyBudget, Budget, BudgetCreate
        │   ├── expense.py           ← Expense, ExpenseCreate, PaymentMethod
        │   └── responses.py         ← DashboardSummary, DeleteResult, APIResponse, etc.
        ├── routes/
        │   ├── categories.py        ← /categories CRUD
        │   ├── budgets.py           ← /budgets CRUD
        │   ├── expenses.py          ← /expenses CRUD
        │   ├── dashboard.py         ← /dashboard/{month}, /summary/{month}
        │   └── users.py             ← /users/me, /users/seed, /users/reset
        ├── services/
        │   ├── budget_service.py    ← category and budget business logic
        │   ├── expense_service.py   ← expense CRUD with calculation pipeline
        │   ├── message_service.py   ← notification message generation
        │   └── notification_service.py ← FCM placeholder
        └── utils/
            ├── calculations.py      ← ALL financial maths (pure functions, no DB calls)
            └── validators.py        ← input validation functions
```

---

## Key design rules

**All financial maths lives in `utils/calculations.py`.**
Services call it, routes read the results, AI reads the results. Nothing else
touches the numbers. This is a hard rule from the project spec (section 4).

**Decimal throughout.**
All monetary values use Python `Decimal`, not `float`. `0.1 + 0.2 == 0.3` with
`Decimal`. On the wire, amounts are JSON strings (`"1800.50"`). Flutter parses
with `Decimal.parse(s)`.

**Store is swappable.**
`db/store.py` exports `get_store()`. It returns the in-memory `LocalStore` when
`USE_FIRESTORE=false` (default) or `FirestoreStore` when `USE_FIRESTORE=true`.
Services call `get_store()` — they never import `local_store` or `firestore_store`
directly. Swapping the data layer for Phase 6 requires no changes to services.

**Notifications never fail an expense.**
`notification_service.send_expense_notification()` is called after the expense is
saved. Any failure in notification is caught and logged — it never raises or rolls
back the saved expense (spec section 18).

---

## All API endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/` | Health check, app info |
| GET | `/health` | Load balancer health check |
| POST | `/users/seed` | Load demo budget (spec section 93) |
| POST | `/users/reset` | Clear all data for current user |
| GET | `/users/me` | Current user info |
| POST | `/categories` | Create category |
| GET | `/categories` | List categories |
| GET | `/categories/{id}` | Get one category |
| PUT | `/categories/{id}` | Update category |
| DELETE | `/categories/{id}` | Delete category |
| POST | `/budgets/monthly` | Set monthly income/budget |
| GET | `/budgets/monthly/{month}` | Get monthly budget |
| POST | `/budgets/category` | Set category budget allocation |
| GET | `/budgets/category/{month}` | Get all category allocations for a month |
| POST | `/expenses` | Add expense (validate → calculate → save → notify) |
| GET | `/expenses` | List expenses (filters: month, category, payment method) |
| GET | `/expenses/{id}` | Get one expense |
| PUT | `/expenses/{id}` | Edit expense |
| DELETE | `/expenses/{id}` | Delete expense |
| GET | `/expenses/payment-summary/{month}` | Cash/UPI/Card totals |
| GET | `/dashboard/{month}` | Full dashboard (income, spending, all categories) |
| GET | `/summary/{month}` | Monthly summary for history view |
| GET | `/summary` | List all months with budget data |

---

## Expense creation pipeline

The order is enforced by spec section 20:

```
1. Validate     → validators.validate_expense_input()
2. Calculate    → calculations.calculate_expense_impact()
3. Save         → store.save_expense()
4. Message      → message_service.generate_message()
5. Notify       → notification_service.send_expense_notification()
```

The response includes the saved expense, the full calculation result, and the
notification message — all in one round-trip.

---

## Budget status values

Returned as strings in `budget_status` and `budget_status` fields:

| Value | Remaining % | Meaning |
|-------|-------------|---------|
| `HEALTHY` | > 75% | Well within budget |
| `POSITIVE` | > 50% | Good, over halfway remaining |
| `CAUTION` | > 25% | Getting lower |
| `LOW` | ≥ 0% | Nearly exhausted |
| `EXCEEDED` | < 0% | Over budget |

Thresholds are in `backend/app/config.py` under `BUDGET_THRESHOLDS`.

---

## Environment variables

Copy `.env.example` to `.env` and edit as needed.

| Variable | Default | Description |
|----------|---------|-------------|
| `USE_FIRESTORE` | `false` | `true` to use Firestore instead of in-memory store |
| `FIREBASE_SERVICE_ACCOUNT_PATH` | — | Path to service account JSON (Phase 6) |
| `FCM_API_KEY` | — | Firebase Cloud Messaging key (Phase 8) |
| `OPENAI_API_KEY` | — | AI message generation (Phase 9) |

---

## Reference documents

| File | Contents |
|------|----------|
| `API_DATA_FLOW.md` | Request/response examples for every endpoint, serialization rules, auth |
| `DATETIME_FIXES.md` | Why `datetime.utcnow()` was replaced, what changed, how to verify |
| `FILES_CHANGED.md` | Every file created, deleted, or modified in the audit with reasons |
| `CONVERSATION_SUMMARY.md` | All 8 issues found in the audit, root causes, and fixes applied |
| `CHANGELOG.md` | Full development history from Phase 1 through the audit |

---

## What comes next

**Phase 6 — Firebase**
- Create `backend/app/db/firestore_store.py` matching `local_store.py`'s function signatures
- Set `USE_FIRESTORE=true` in `.env`
- Service layer needs no changes

**Phase 7 — Flutter**
- Use `API_DATA_FLOW.md` as the integration reference
- All amounts are strings — parse with `Decimal.parse()`
- All datetimes are ISO 8601 with `+00:00` — parse with `DateTime.parse()`
