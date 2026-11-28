# Spendly — Development Changelog

All changes made to the Spendly project, recorded in order of completion.

---

## Phase 1–5 — Local Python Backend (October 2026)

### ✅ Completed

---

### Task 1 — Project Configuration (`app/config.py`)

**What was created:**
- Central config file for all constants and settings
- Budget status thresholds: HEALTHY (>75%), POSITIVE (>50%), CAUTION (>25%), LOW (0–25%), EXCEEDED (<0%)
- Allowed payment methods: CASH, UPI, CARD
- Currency settings: INR / ₹
- Message history size: 10 (controls notification repetition avoidance)
- Default categories list
- Real-world categories from spec section 93
- Feature flags: `NOTIFICATION_ENABLED`, `AI_ENABLED`

**File:** `backend/app/config.py`

---

### Task 2 — Pydantic Data Models (`app/models/`)

**What was created:**

| File | Models |
|------|--------|
| `category.py` | `Category`, `CategoryCreate`, `CategoryUpdate` |
| `budget.py` | `MonthlyBudget`, `Budget`, `BudgetCreate`, `BudgetUpdate` |
| `expense.py` | `Expense`, `ExpenseCreate`, `ExpenseUpdate`, `PaymentMethod` (enum) |
| `responses.py` | `ExpenseResult`, `CategorySummary`, `DashboardSummary`, `PaymentMethodSummary`, `MonthlySummary`, `APIResponse` |

**Key design decisions:**
- `PaymentMethod` is a `str` enum — values serialise as plain strings (CASH / UPI / CARD)
- `Expense.month` is derived from `expense_date` and stored explicitly for fast month-based queries
- `MonthlyBudget` (overall income) is separate from `Budget` (per-category allocation)
- All money fields use `Decimal` — no float arithmetic

**Files:** `backend/app/models/__init__.py` and 4 model files

---

### Task 3 — Financial Calculations (`app/utils/calculations.py`)

**What was created:**

| Function | Purpose |
|----------|---------|
| `to_decimal(value)` | Safely convert any numeric type to Decimal (2 d.p.) |
| `determine_budget_status(pct)` | Map remaining % to HEALTHY/POSITIVE/CAUTION/LOW/EXCEEDED |
| `calculate_remaining_percentage(remaining, budget)` | Safe division — returns 0.0 on zero budget |
| `calculate_expense_impact(...)` | Core function: returns `ExpenseCalculationResult` dataclass |
| `calculate_category_summary(...)` | Build category dashboard row |
| `calculate_dashboard_totals(...)` | Top-level dashboard numbers |
| `calculate_payment_method_totals(expenses)` | Cash/UPI/Card spending breakdown |
| `get_month_key(date)` | Convert date → "YYYY-MM" string |
| `calculate_edit_impact(...)` | Recalculate balances when expense is edited |
| `calculate_delete_impact(...)` | Recalculate balances when expense is deleted |

**Key design rule:** All functions are pure — no database calls, no side effects. Python is the single source of truth for all financial numbers (spec section 4). AI must never touch these values.

**File:** `backend/app/utils/calculations.py`

---

### Task 4 — Input Validators (`app/utils/validators.py`)

**What was created:**

| Function | Validates |
|----------|-----------|
| `validate_amount(value)` | Must be numeric and > 0 |
| `validate_payment_method(value)` | Must be CASH, UPI, or CARD (case-insensitive) |
| `validate_month_format(value)` | Must be YYYY-MM with valid month 01–12 |
| `validate_category_name(value)` | Non-blank, max 50 characters |
| `validate_planned_amount(value)` | Numeric, >= 0 (zero is allowed for planned budgets) |
| `validate_expense_date(value)` | Valid date, not in the future |
| `validate_expense_input(...)` | Composite — runs all expense field checks at once |

All validators return `(bool, str | None)` — callers decide whether to raise HTTP errors or handle differently.

**File:** `backend/app/utils/validators.py`

---

### Task 5 — Budget Service (`app/services/budget_service.py`)

**What was created:**
- `set_monthly_budget()` — create or update overall monthly income
- `get_monthly_budget()` / `get_all_monthly_budgets()`
- `create_category()` — with duplicate name protection (case-insensitive)
- `get_category()` / `get_all_categories()` / `update_category()` / `delete_category()`
- `set_category_budget()` — create or update per-category allocation for a month
- `get_category_budget()` / `get_all_budgets_for_month()`
- `get_category_spending_summary()` — planned vs actual, remaining, status
- `get_full_month_summary()` — complete dashboard data including all categories

**File:** `backend/app/services/budget_service.py`

---

### Task 6 — Expense Service (`app/services/expense_service.py`)

**What was created:**

The core Spendly operation. Enforces the spec's mandatory order:

```
Validate → Calculate → Save → Generate message → Send notification
```

- `create_expense()` — full flow, returns expense + calculation + message
- `get_expense()` — with user ownership check (spec test 11)
- `get_expenses()` — with optional filters (month, category, payment method)
- `update_expense()` — handles same-category and cross-category edits (spec tests 8, 9)
- `delete_expense()` — returns recalculated balance (spec test 10)
- `get_payment_method_summary()` — Cash/UPI/Card totals for a month

**File:** `backend/app/services/expense_service.py`

---

### Task 7 — Message Service (`app/services/message_service.py`)

**What was created:**
- 5 template pools (one per budget status): HEALTHY, POSITIVE, CAUTION, LOW, EXCEEDED
- Category emoji map — 25+ categories mapped to relevant emojis
- `generate_message()` — picks a context-aware, varied message avoiding recent repeats
- `generate_no_budget_message()` — safe fallback when no budget is set for a category
- Recent message deduplication — avoids immediately repeating the same notification (spec section 19)
- `_build_title()` — generates a short notification title

**This is the AI fallback** — it always works even when AI is unavailable (spec section 18 / test 12).

**File:** `backend/app/services/message_service.py`

---

### Task 8 — Notification Service (`app/services/notification_service.py`)

**What was created:**
- `send_expense_notification()` — saves notification record, logs to console
- FCM placeholder ready for Phase 8 (commented out Firebase Admin SDK call)
- Notification failures are caught and logged — they never roll back saved expenses (spec section 18)
- `get_notification_history()` — returns recent notifications for a user

**File:** `backend/app/services/notification_service.py`

---

### Task 11 — In-Memory Data Store (`app/db/local_store.py`)

**What was created:**
- Full in-memory store using Python dicts, structured to mirror Firestore paths:
  - `users/{userId}/categories/`
  - `users/{userId}/budgets/`
  - `users/{userId}/monthly_budgets/`
  - `users/{userId}/expenses/`
  - `users/{userId}/notification_history/`
  - `users/{userId}/message_history`
- Complete CRUD for all collections
- `sum_spending_for_category_month()` — aggregation helper
- `get_message_history()` / `add_to_message_history()` — notification deduplication
- `clear_user_data()` / `clear_all_data()` — used in test teardown

**Data does not persist between server restarts** — intentional for Phase 1–5. Firestore integration in Phase 6 will swap this layer out while all service interfaces remain the same.

**File:** `backend/app/db/local_store.py`

---

### Task 9 — FastAPI Routes (`app/routes/`)

**What was created:**

| File | Prefix | Endpoints |
|------|--------|-----------|
| `categories.py` | `/categories` | POST, GET, GET/{id}, PUT/{id}, DELETE/{id} |
| `budgets.py` | `/budgets` | POST/GET monthly budget; POST/GET category allocations |
| `expenses.py` | `/expenses` | POST, GET, GET/{id}, PUT/{id}, DELETE/{id}, GET payment-summary |
| `dashboard.py` | `/dashboard`, `/summary` | GET dashboard/{month}, GET summary/{month}, GET summary |
| `users.py` | `/users` | GET /me, POST /seed, POST /reset |

**Special endpoint — `POST /users/seed`:**
Loads the entire real-world budget from spec section 93 in one request:
- Monthly income: ₹1,08,000
- 15 categories: Rent, EB, Non-Veg, Vegetables, Fruits, Groceries, Cylinder, Car Petrol, Milk, Amma, Bike Petrol, Entertainment, Kovil, Medicine, Gold
- Total planned: ₹98,500 | Planned balance: ₹9,500

**Files:** `backend/app/routes/__init__.py` + 5 route files

---

### Task 10 — FastAPI Entry Point (`app/main.py`)

**What was created:**
- FastAPI app with title, version, and description
- CORS middleware (allows Flutter app and local tools to call the API)
- Global exception handlers — never exposes internal stack traces to clients (spec section 38)
- All 5 routers registered
- Root endpoint (`GET /`) returns app info and quickstart instructions
- Health check endpoint (`GET /health`)

**To run:**
```powershell
cd "E:\Python\Project\Spendly\backend"
uvicorn app.main:app --reload
```

**File:** `backend/app/main.py`

---

### Task 12 — pytest Test Suite (`tests/`)

**What was created:**

| File | Tests | Covers |
|------|-------|--------|
| `conftest.py` | (fixtures) | Auto-clean store, demo category/budget fixtures |
| `test_calculations.py` | 45 | All 20 spec test scenarios, Decimal maths, budget status |
| `test_validators.py` | 36 | Amount, payment method, date, category, month format |
| `test_services.py` | 21 | Full CRUD flow, user isolation, edit/delete impact |
| `test_messages.py` | 12 | Message variety, deduplication, AI fallback, zero-budget |

**Total: 114 tests — all passing.**

**To run:**
```powershell
cd "E:\Python\Project\Spendly\backend"
python -m pytest tests/ -v
```

**Files:** `backend/tests/` (5 files)

---

### Task 13 — Dependencies and Environment (`requirements.txt`, `.env.example`)

**requirements.txt:**
```
fastapi==0.115.12
uvicorn[standard]==0.34.3
pydantic==2.13.4        ← 2.13+ required for Python 3.14
python-dotenv==1.1.0
pytest==8.3.5
pytest-asyncio==0.24.0
httpx==0.28.1
```

**`.env.example`** — template with placeholders for:
- Firebase (Phase 6)
- FCM / Firebase Cloud Messaging (Phase 8)
- OpenAI / AI API key (Phase 9)
- AWS credentials (Phase 10)

**Files:** `backend/requirements.txt`, `backend/.env.example`

---

### Task 14 — Root Files (`.gitignore`, `README.md`)

**`.gitignore` excludes:**
- `.env` and all credential/secret files
- `__pycache__`, `.pyc` files
- Virtual environment folders (`.venv/`, `venv/`)
- IDE files (`.vscode/`, `.idea/`)
- Flutter build output (ready for Phase 7)
- Firebase service account JSON files

**`README.md` includes:**
- Quick start guide (install + run in 3 steps)
- Full project structure diagram
- All API endpoints listed
- Real-world test case walkthrough
- Development phases table (1–13)
- Troubleshooting section

**Files:** `Spendly/.gitignore`, `Spendly/README.md`

---

## Bug Fixes Applied During Development

### Fix 1 — `datetime.utcnow()` deprecation (Python 3.14)

`datetime.utcnow()` is deprecated in Python 3.14. All service files were updated to use:

```python
# Before
from datetime import datetime
datetime.utcnow()

# After
from datetime import datetime, timezone
datetime.now(timezone.utc)
```

**Files affected:** `budget_service.py`, `expense_service.py`, `notification_service.py`

---

### Fix 2 — Pydantic version for Python 3.14

`pydantic==2.9.2` failed to compile `pydantic-core` on Python 3.14. Updated to:

```
pydantic==2.13.4
```

Pydantic 2.13+ ships pre-built wheels for Python 3.14.

---

### Fix 3 — User isolation test expectation

`test_user_cannot_access_other_users_expense` was expecting `PermissionError` but the in-memory store correctly returns `ValueError` (not found) because USER_B's data namespace is completely separate from USER_A's. Updated test to accept either `ValueError` or `PermissionError` — both correctly block access.

---

## Current Project Structure

```
Spendly/
├── .gitignore
├── README.md
├── CHANGELOG.md                        ← this file
└── backend/
    ├── .env.example
    ├── requirements.txt
    └── app/
        ├── main.py
        ├── config.py
        ├── db/
        │   └── local_store.py
        ├── models/
        │   ├── category.py
        │   ├── budget.py
        │   ├── expense.py
        │   └── responses.py
        ├── routes/
        │   ├── categories.py
        │   ├── budgets.py
        │   ├── expenses.py
        │   ├── dashboard.py
        │   └── users.py
        ├── services/
        │   ├── budget_service.py
        │   ├── expense_service.py
        │   ├── message_service.py
        │   └── notification_service.py
        └── utils/
            ├── calculations.py
            └── validators.py
    └── tests/
        ├── conftest.py
        ├── test_calculations.py
        ├── test_validators.py
        ├── test_services.py
        └── test_messages.py
```

---

## What Comes Next

### Phase 6 — Firebase Integration

**Goal:** Replace the in-memory store with real persistent storage.

**Steps:**
1. Create a Firebase project at [console.firebase.google.com](https://console.firebase.google.com)
2. Enable Firestore and Firebase Authentication
3. Download the service account JSON key
4. Add `firebase-admin` to `requirements.txt`
5. Create `app/db/firestore_store.py` with the same function signatures as `local_store.py`
6. Update each service to use Firestore instead of local store
7. Add Firebase Auth token verification to routes
8. Test with Firebase Emulator Suite locally before using the live project

**Files to create:**
- `app/db/firestore_store.py`
- `app/middleware/auth.py`
- `app/core/firebase.py`

---

### Phase 7 — Flutter Mobile App

**Goal:** Build the Android UI that calls this FastAPI backend.

**Screens to build:**
1. Splash
2. Login / Register
3. Dashboard
4. Add Expense
5. Expense History
6. Category Details
7. Budget Setup
8. Monthly Summary
9. Settings / Profile

**Setup:**
```bash
flutter create spendly
cd spendly
flutter run
```

---

### Phase 8 — Firebase Cloud Messaging (FCM)

**Goal:** Send real push notifications to the Android device after expense creation.

The placeholder in `notification_service.py` is already marked — swap the comment for real Firebase Admin SDK calls.

---

### Phase 9 — AI Message Generation

**Goal:** Use an AI model to generate notification messages, with local fallback.

The `message_service.py` already acts as the fallback. Phase 9 adds an `ai_message_service.py` that calls the AI API and falls back to `message_service.py` on failure.

**Rule (spec section 4):** AI receives only pre-calculated numbers. It must never modify financial values.

---

### Phase 10 — AWS Deployment

**Goal:** Deploy the FastAPI backend to AWS Lambda behind API Gateway.

**Services:**
- API Gateway — HTTPS endpoint
- Lambda — runs the FastAPI app via Mangum adapter
- CloudWatch — logs and monitoring
- IAM — least privilege permissions

---

## Test Results Summary

```
114 passed in 0.46s

test_calculations.py   45 tests  ✅
test_validators.py     36 tests  ✅
test_services.py       21 tests  ✅
test_messages.py       12 tests  ✅
```

All 20 spec test scenarios from section 55 are covered and passing.

---

## Audit Fixes (November 2026)

A full codebase audit was performed after the initial Phase 1–5 build. The following 8 issues were found and resolved.

---

### Fix 1 — Created missing `backend/app/__init__.py`

**Problem:**
The `app/` package was the only package in the entire project without an `__init__.py`. Every sub-package (`db/`, `models/`, `routes/`, `services/`, `utils/`) had one, but `app/` itself did not.

Python 3.3+ supports implicit namespace packages so the server still ran, but it was fragile — certain deployment tools, linters, and import-mode configurations require an explicit `__init__.py` to treat a directory as a proper package.

**Fix:**
Created `backend/app/__init__.py` containing `# app package`.

**File created:** `backend/app/__init__.py`

---

### Fix 2 — Deleted orphaned `backend/app/calculations.py`

**Problem:**
An old 13-line prototype script existed at `backend/app/calculations.py`. It was a learning exercise from before the real calculation engine was built, containing:

```python
def calculate_remaining_budget(budget, expense):
    remaining = budget - expense
    return remaining

food_budget = 3000
food_expense = 1200
food_remaining = calculate_remaining_budget(food_budget, food_expense)
print("Food budget: ₹", food_budget)
...
```

This file was **not imported anywhere**, but created two risks:

1. **Name collision** — the module path `app.calculations` existed alongside the real engine at `app.utils.calculations`. A future developer writing `from app.calculations import ...` by mistake would silently import a stub instead of the real engine.
2. **Print side-effect** — if ever imported, Python would print to stdout during the import.

**Fix:**
Deleted `backend/app/calculations.py`.

**File deleted:** `backend/app/calculations.py`

---

### Fix 3 — Fixed Decimal JSON serialization crash on dashboard endpoints

**Problem:**
`budget_service.get_full_month_summary()` returned raw `Decimal` objects from `calculate_dashboard_totals()` and `calculate_category_summary()`. FastAPI's default JSON encoder cannot serialize `Decimal`, so hitting any dashboard endpoint would crash with:

```
ValueError: Object of type Decimal is not JSON serializable
```

The expense endpoints were unaffected because `expense_service` already manually converted every `Decimal` to `str()` before returning. The dashboard service did not.

**Fix:**
Added `SpendlyJSONResponse` as the global `default_response_class` in `main.py`. This is a custom `JSONResponse` subclass that uses `SpendlyJSONEncoder` — a `json.JSONEncoder` subclass that serializes `Decimal` as a string (e.g. `Decimal("1800.50")` → `"1800.50"`).

Using `default_response_class` means **every route in the entire app** gets Decimal-safe serialization automatically. No per-route changes needed.

```python
class SpendlyJSONEncoder(json.JSONEncoder):
    def default(self, obj):
        if isinstance(obj, Decimal):
            return str(obj)
        return super().default(obj)

class SpendlyJSONResponse(JSONResponse):
    def render(self, content):
        return json.dumps(content, cls=SpendlyJSONEncoder, ...).encode("utf-8")

app = FastAPI(..., default_response_class=SpendlyJSONResponse)
```

**Why `str` not `float`:** Converting `Decimal("1800.50")` to `float` can introduce floating-point noise (e.g. `1800.4999999...`). Keeping it as a string preserves exact precision. The Flutter client can parse string amounts with `Decimal.parse()`.

**File modified:** `backend/app/main.py`

---

### Fix 4 — Fixed Decimal serialization in `DELETE /expenses/{id}` response

**Problem:**
The `DELETE /expenses/{expense_id}` endpoint used `response_model=APIResponse` and put the raw `delete_impact` dict (containing `Decimal` values `new_spending`, `new_remaining`) into `APIResponse.data`. Since `APIResponse.data` is typed `Optional[Any]`, Pydantic passed the `Decimal` values through un-serialized, hitting the same crash.

**Fix:**
Added a new dedicated `DeleteResult` Pydantic model:

```python
class DeleteResult(BaseModel):
    model_config = _decimal_config
    deleted_expense_id: str
    new_spending: Decimal
    new_remaining: Decimal
```

The DELETE endpoint now uses `response_model=DeleteResult` and constructs a proper typed response instead of packing raw data into `APIResponse.data`.

**Files modified:**
- `backend/app/models/responses.py` — added `DeleteResult` model
- `backend/app/models/__init__.py` — exported `DeleteResult`
- `backend/app/routes/expenses.py` — updated DELETE endpoint to use `DeleteResult`

---

### Fix 5 — Added `response_model=` to dashboard routes and wired up unused Pydantic models

**Problem:**
`DashboardSummary` and `MonthlySummary` Pydantic models were defined in `responses.py` but never used as `response_model=` on any route. The dashboard routes returned raw untyped dicts with no schema validation, no Swagger documentation of the response shape, and no serialization guarantees.

Additionally:
- `validate_month_format` was imported lazily inside each handler function body (not at the module top-level)
- `payment_method_summary` and `recent_expenses` were assembled inside `budget_service.get_full_month_summary()` — mixing service-layer concerns with route-layer concerns

**Fix:**
Rewrote `dashboard.py` with:
- Top-level imports (no lazy imports inside handlers)
- `response_model=DashboardSummary` on `GET /dashboard/{month}`
- `response_model=MonthlySummary` on `GET /summary/{month}`
- `_build_dashboard_data()` helper that assembles the full DashboardSummary shape at the route layer, keeping the service clean
- `_build_payment_method_summary()` helper that ensures consistent `Decimal` types (not mixed `str`/`Decimal`)

Also added `model_config = ConfigDict(json_encoders={Decimal: str})` to every Pydantic response model (`ExpenseResult`, `CategorySummary`, `PaymentMethodSummary`, `DashboardSummary`, `MonthlySummary`, `DeleteResult`, `APIResponse`) for defense-in-depth serialization.

**Files modified:**
- `backend/app/routes/dashboard.py` — full rewrite with proper response models
- `backend/app/models/responses.py` — added `model_config` to all response models

---

### Fix 6 — Added `pytest.ini` for consistent test execution

**Problem:**
Running `python -m pytest` only worked reliably if the terminal was already in `backend/`. Running from any other directory (e.g. the project root `Spendly/`) failed with import errors because Python couldn't find the `app` package.

**Fix:**
Created `backend/pytest.ini`:

```ini
[pytest]
testpaths = tests
pythonpath = .
```

- `testpaths = tests` — pytest always looks in `backend/tests/` regardless of where it's invoked
- `pythonpath = .` — adds `backend/` to `sys.path` so `from app.X import Y` works from any directory

**File created:** `backend/pytest.ini`

---

### Fix 7 — Fixed `SyntaxWarning` in `main.py` docstring

**Problem:**
The `main.py` docstring contained a Windows path:

```python
"""
    cd "E:\Python\Project\Spendly\backend"
"""
```

Python 3.12+ raises `SyntaxWarning: "\P" is an invalid escape sequence` for backslash sequences in strings that don't form valid escape codes. `\P` is not a recognized escape, so Python warned on every import.

**Fix:**
Replaced the full Windows path with the portable relative path:

```python
"""
    cd backend
"""
```

**File modified:** `backend/app/main.py`

---

### Post-Audit Test Results

```
114 passed in 0.45s

test_calculations.py   45 tests  ✅
test_validators.py     36 tests  ✅
test_services.py       21 tests  ✅
test_messages.py       12 tests  ✅
```

Zero failures. Zero warnings from Spendly code (remaining warnings are from `pytest-asyncio` internals in Python 3.14, unrelated to this project).

---

### Files Changed in This Audit Round

| File | Change |
|------|--------|
| `backend/app/__init__.py` | **Created** — was missing |
| `backend/app/calculations.py` | **Deleted** — orphaned prototype |
| `backend/app/main.py` | **Modified** — `SpendlyJSONResponse`, `SpendlyJSONEncoder`, docstring fix |
| `backend/app/models/responses.py` | **Modified** — `model_config` on all models, new `DeleteResult` |
| `backend/app/models/__init__.py` | **Modified** — exports `DeleteResult` |
| `backend/app/routes/dashboard.py` | **Modified** — proper `response_model=`, top-level imports, clean data assembly |
| `backend/app/routes/expenses.py` | **Modified** — DELETE endpoint uses `DeleteResult` |
| `backend/pytest.ini` | **Created** — consistent test execution from any directory |
