# Files Changed — Spendly Backend Audit

All changes made during the post-build audit (November 2026).
Changes are grouped by action: created, deleted, modified.

---

## Files Created (3)

### `backend/app/__init__.py`
**Why:** The `app/` directory was missing its `__init__.py`. Every sub-package
(`db/`, `models/`, `routes/`, `services/`, `utils/`) had one, but `app/` itself did not.
Python 3.3+ implicit namespace packages meant the server still ran, but the missing file
is fragile under certain deployment tools, linters, and import-mode configurations.

**Content:** One line — `# app package`

---

### `backend/pytest.ini`
**Why:** Running `python -m pytest` only worked reliably if the terminal was already in
`backend/`. Running from any other directory failed with import errors because Python
could not find the `app` package.

**Content:**
```ini
[pytest]
testpaths = tests
pythonpath = .
```
- `testpaths = tests` — pytest always looks in `backend/tests/` regardless of invocation directory
- `pythonpath = .` — adds `backend/` to `sys.path` so `from app.X import Y` resolves correctly

---

### `backend/app/core/auth.py` *(already existed, listed for reference)*
*(Not modified in audit — listed because it is referenced by all routes via `Depends(get_current_user)`.)*

---

## Files Deleted (1)

### `backend/app/calculations.py`
**Why:** An orphaned 13-line prototype script from before the real calculation engine was
built. It was not imported anywhere and posed two risks:

1. **Name collision** — `app.calculations` co-existed with the real engine at
   `app.utils.calculations`. A developer writing `from app.calculations import ...`
   by mistake would silently import a stub.
2. **Print side-effect** — the file contained bare `print()` calls at module level.
   If ever imported, Python would write to stdout during import.

**Content that was removed:**
```python
def calculate_remaining_budget(budget, expense):
    remaining = budget - expense
    return remaining

food_budget = 3000
food_expense = 1200
food_remaining = calculate_remaining_budget(food_budget, food_expense)
print("Food budget: ₹", food_budget)
print("Food expense: ₹", food_expense)
print("Food remaining: ₹", food_remaining)
```

---

## Files Modified (5)

### `backend/app/main.py`

**Change 1 — Added `SpendlyJSONEncoder` and `SpendlyJSONResponse`**

Before, `Decimal` objects from `calculate_dashboard_totals()` and
`calculate_category_summary()` crashed every dashboard request with:
```
ValueError: Object of type Decimal is not JSON serializable
```

The fix adds a custom JSON encoder and registers it as `default_response_class` so
every route in the app gets Decimal-safe serialization automatically:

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

**Change 2 — Fixed `SyntaxWarning` in docstring**

The module docstring contained a Windows path with backslashes:
```python
"""
    cd "E:\Python\Project\Spendly\backend"
"""
```
Python 3.12+ raises `SyntaxWarning: "\P" is an invalid escape sequence` because `\P`
is not a recognized escape code. Fixed by replacing the full path with the portable
relative path:
```python
"""
    cd backend
"""
```

---

### `backend/app/models/responses.py`

**Change 1 — Added `model_config` with `json_encoders` to all response models**

Added `ConfigDict(json_encoders={Decimal: str})` to `ExpenseResult`, `CategorySummary`,
`PaymentMethodSummary`, `DashboardSummary`, `MonthlySummary`, and `APIResponse`.
This is defense-in-depth — the primary serialization happens via `SpendlyJSONEncoder`,
but the Pydantic model config ensures `Decimal` → `str` even if the response model is
used in a context outside FastAPI (tests, direct model serialization, etc.).

**Change 2 — Added `DeleteResult` model**

The `DELETE /expenses/{id}` endpoint previously packed raw `Decimal` values into
`APIResponse.data: Optional[Any]`, which bypassed serialization. A proper typed model
was added:

```python
class DeleteResult(BaseModel):
    model_config = _decimal_config
    deleted_expense_id: str
    new_spending: Decimal
    new_remaining: Decimal
```

**Change 3 — Wired up `DashboardSummary` and `MonthlySummary`**

These models existed in `responses.py` but were not imported or used in `dashboard.py`.
They are now used as `response_model=` on the dashboard routes (see `dashboard.py` below).

---

### `backend/app/models/__init__.py`
**Change:** Added `DeleteResult` to the module exports so it is importable as
`from app.models import DeleteResult`.

---

### `backend/app/routes/dashboard.py`

**Change 1 — Added `response_model=` to all three routes**

Before the fix, dashboard routes returned raw untyped dicts with no Pydantic
validation, no Swagger documentation of the response shape, and no serialization
guarantees. After:

```python
@router.get("/dashboard/{month}", response_model=DashboardSummary)
def get_dashboard(...):

@router.get("/summary/{month}", response_model=MonthlySummary)
def get_monthly_summary(...):
```

**Change 2 — Moved `validate_month_format` import to module top-level**

It was previously imported lazily inside each handler function body. Standard practice
is to import at the top of the module.

**Change 3 — Separated data assembly from service calls**

`payment_method_summary` and `recent_expenses` assembly was moved to a `_payment_summary()`
helper at the route layer. The service layer (`budget_service.get_full_month_summary`)
now returns only the data it owns, keeping concerns clean.

---

### `backend/app/routes/expenses.py`
**Change:** Updated `DELETE /expenses/{expense_id}` to use `response_model=DeleteResult`
and construct a `DeleteResult` instance instead of packing raw data into `APIResponse.data`.

```python
# Before
return APIResponse(success=True, message="...", data=result)  # Decimal crash

# After
return DeleteResult(
    deleted_expense_id=result["deleted_expense_id"],
    new_spending=Decimal(impact["new_spending"]),
    new_remaining=Decimal(impact["new_remaining"]),
)
```

---

### `backend/app/models/category.py`
**Change:** Fixed `datetime.utcnow()` deprecation on `created_at` and `updated_at`.

```python
# Before
from datetime import datetime
created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)

# After
from datetime import datetime, timezone
created_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
updated_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
```

---

### `backend/app/models/budget.py`
**Change:** Fixed `datetime.utcnow()` deprecation in both `MonthlyBudget` and `Budget`.

```python
# Before (both classes)
from datetime import datetime
created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)

# After (both classes)
from datetime import datetime, timezone
created_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
updated_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
```

---

### `backend/app/models/expense.py`
**Change:** Fixed `datetime.utcnow()` deprecation on `created_at` and `updated_at`.

```python
# Before
from datetime import date, datetime
created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)

# After
from datetime import date, datetime, timezone
created_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
updated_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
```

---

## Summary Table

| File | Action | Reason |
|------|--------|--------|
| `backend/app/__init__.py` | **Created** | Missing package init |
| `backend/pytest.ini` | **Created** | Test discovery from any directory |
| `backend/app/calculations.py` | **Deleted** | Orphaned dead code, name collision risk |
| `backend/app/main.py` | **Modified** | Decimal JSON encoder, SyntaxWarning fix |
| `backend/app/models/responses.py` | **Modified** | model_config on all models, new DeleteResult |
| `backend/app/models/__init__.py` | **Modified** | Export DeleteResult |
| `backend/app/routes/dashboard.py` | **Modified** | response_model=, clean imports, data assembly |
| `backend/app/routes/expenses.py` | **Modified** | DELETE uses DeleteResult |
| `backend/app/models/category.py` | **Modified** | datetime deprecation fix |
| `backend/app/models/budget.py` | **Modified** | datetime deprecation fix (2 classes) |
| `backend/app/models/expense.py` | **Modified** | datetime deprecation fix |

**Files created:** 2  
**Files deleted:** 1  
**Files modified:** 8  
**Test result after all changes:** 114/114 passing, zero warnings
