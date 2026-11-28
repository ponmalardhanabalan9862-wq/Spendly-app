# Datetime Deprecation Fix Reference

## The Problem

`datetime.utcnow()` is deprecated in Python 3.12+ and raises a `DeprecationWarning`.
In Python 3.14 it will be removed entirely.

The warning message:
```
DeprecationWarning: datetime.datetime.utcnow() is deprecated and scheduled for removal
in a future version. Use timezone-aware objects to represent datetimes in UTC:
datetime.datetime.now(datetime.timezone.utc).
```

The core issue is that `datetime.utcnow()` returns a **naive** datetime — a datetime with
no timezone info attached. This makes it ambiguous: code that receives it cannot tell
whether it's UTC, local time, or something else.

---

## Where It Was Found

Three model files used `datetime.utcnow()` as the default factory for `created_at`
and `updated_at` fields.

### `backend/app/models/category.py`
```python
# BEFORE (deprecated)
from datetime import datetime

created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)
```

### `backend/app/models/budget.py`
Two classes affected — `MonthlyBudget` and `Budget`:
```python
# BEFORE (deprecated)
from datetime import datetime

# In MonthlyBudget:
created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)

# In Budget:
created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)
```

### `backend/app/models/expense.py`
```python
# BEFORE (deprecated)
from datetime import date, datetime

created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)
```

The service files (`budget_service.py`, `expense_service.py`, `notification_service.py`)
were already using `datetime.now(timezone.utc)` — they were fixed earlier. Only the
model layer still had the deprecated calls.

---

## The Fix

### Pattern applied to all three model files

**Step 1 — Update the import:**
```python
# BEFORE
from datetime import datetime

# AFTER
from datetime import datetime, timezone
```

**Step 2 — Replace the Field default_factory:**
```python
# BEFORE
created_at: datetime = Field(default_factory=datetime.utcnow)
updated_at: datetime = Field(default_factory=datetime.utcnow)

# AFTER
created_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
updated_at: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))
```

**Why a lambda?**
`Field(default_factory=...)` expects a callable with no arguments.
`datetime.now` requires the `tz` argument, so it cannot be passed directly —
`datetime.now(timezone.utc)` is a call, not a callable.
Wrapping it in `lambda: datetime.now(timezone.utc)` makes it a zero-argument callable
that Pydantic can call each time a new model instance is created.

---

## What Changed in Each File

| File | Lines changed | Deprecations fixed |
|------|--------------|-------------------|
| `backend/app/models/category.py` | Import + 2 Field defaults | 2 |
| `backend/app/models/budget.py` | Import + 4 Field defaults (2 classes) | 4 |
| `backend/app/models/expense.py` | Import + 2 Field defaults | 2 |
| `backend/app/services/budget_service.py` | Already fixed | 0 (was done earlier) |
| `backend/app/services/expense_service.py` | Already fixed | 0 (was done earlier) |
| `backend/app/services/notification_service.py` | Already fixed | 0 (was done earlier) |

**Total deprecated calls removed: 8** (across 3 model files).

---

## Effect on API Output

After the fix, all `created_at` and `updated_at` fields in API responses are
**timezone-aware ISO 8601 strings** with explicit UTC offset:

```json
{
  "created_at": "2026-10-20T08:32:08.468263+00:00",
  "updated_at": "2026-10-20T08:32:08.468263+00:00"
}
```

Before the fix, they would have been naive (no `+00:00` suffix):
```json
{
  "created_at": "2026-10-20T08:32:08.468263",
  "updated_at": "2026-10-20T08:32:08.468263"
}
```

The `+00:00` suffix is required for Flutter's `DateTime.parse()` to treat the value
as UTC rather than local time.

---

## Verifying No Deprecations Remain

Run pytest with deprecation warnings promoted to errors — if any `utcnow()` calls
remain, the test run will fail:

```powershell
cd "E:\Python\Project\Spendly\backend"
python -W error::DeprecationWarning -m pytest tests/ -q
```

Expected output (all tests pass, no warnings):
```
114 passed in 0.46s
```

---

## Python Version Compatibility

| Python version | `datetime.now(timezone.utc)` | `datetime.utcnow()` |
|----------------|------------------------------|---------------------|
| 3.11 | ✅ Works | ✅ Works (no warning) |
| 3.12 | ✅ Works | ⚠️ DeprecationWarning |
| 3.13 | ✅ Works | ⚠️ DeprecationWarning |
| 3.14 | ✅ Works | ❌ Removed |

The fix is backward-compatible — `datetime.now(timezone.utc)` has been available
since Python 3.2.

---

## Service Layer Pattern (already correct)

For reference, here is how the service files correctly create timestamps when building
records to save:

```python
# budget_service.py, expense_service.py — already using the correct pattern
from datetime import datetime, timezone

record = {
    "id": str(uuid.uuid4()),
    ...
    "created_at": datetime.now(timezone.utc).isoformat(),
    "updated_at": datetime.now(timezone.utc).isoformat(),
}
```

Service files store datetimes as ISO 8601 strings directly (`.isoformat()` called
immediately). Model files use `Field(default_factory=...)` which stores a `datetime`
object — FastAPI then serializes it to a string when building the JSON response.
Both approaches produce the same wire format.
