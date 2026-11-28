# Spendly — Monthly Expense Tracker

## 1. Project Overview

Spendly is a monthly personal expense tracking application designed to help users:

- Set a monthly budget.
- Create and manage spending categories.
- Assign a monthly budget to each category.
- Add expenses.
- Select a payment method: Cash, UPI, or Card.
- View category spending and remaining balances.
- View total monthly spending and remaining budget.
- View spending by payment method.
- Receive a friendly notification after adding an expense.
- Receive context-aware and varied notification messages.
- View, edit, and delete expenses.
- View monthly summaries and analytics.
- Eventually use charts and other insights.

The application should be designed so it can eventually be published on the Google Play Store.

---

## 2. Technology Stack

### Frontend

- Flutter / Dart

### Backend

- Python
- FastAPI

### Database

- Firebase Firestore

### Authentication

- Firebase Authentication

### Cloud

AWS services:

- API Gateway
- AWS Lambda
- CloudWatch
- IAM
- EventBridge if scheduled processing becomes necessary

### Notifications

- Firebase Cloud Messaging (FCM)

### Version Control

- Git
- GitHub

### Local Development

- Python locally
- FastAPI locally
- Firebase Emulator Suite where appropriate
- Flutter Android emulator or physical Android device

---

## 3. High-Level Architecture

```text
Flutter Android App
        |
        | HTTPS
        v
AWS API Gateway
        |
        v
AWS Lambda
        |
        v
Python / FastAPI logic
        |
        +----> Firebase Authentication
        |
        +----> Firebase Firestore
        |
        +----> Firebase Cloud Messaging
```

Authentication:

```text
Flutter -> Firebase Authentication
```

Notifications:

```text
Backend -> Firebase Cloud Messaging -> Android device
```

For local development:

```text
Flutter
   |
   v
Local FastAPI
   |
   v
Firebase development environment / Emulator
```

Do not start with AWS. Make the application work locally first.

---

# 4. Core Architecture Principle

The financial calculations must **not** depend on AI.

Python must remain responsible for:

- Calculating expenses.
- Calculating remaining budget.
- Calculating percentages.
- Detecting budget limits.
- Determining whether a category is over budget.
- Calculating monthly totals.
- Validating amounts.
- Validating categories.
- Validating payment methods.

AI, if added later, should only generate friendly notification wording.

For example:

```text
Budget = ₹3,000
Previous spending = ₹850
New expense = ₹350

New spending = ₹1,200
Remaining = ₹1,800
```

Python calculates those values.

The AI may turn those facts into:

> "₹350 just joined your food adventure! 🍜 You've still got ₹1,800 left in your food budget."

The AI must never calculate or modify financial values.

---

# 5. User Authentication

Users should be able to:

- Register.
- Login.
- Logout.
- Reset password.
- Maintain their own profile.
- Delete their account.

Every user's data must be isolated.

User A must never be able to access User B's:

- Expenses.
- Budgets.
- Categories.
- Summaries.
- Notification history.
- Profile data.

Never expose Firebase service account credentials inside the mobile application.

Never store sensitive credentials in Flutter.

Use environment variables locally and appropriate secret management in production.

---

# 6. Monthly Budget

The user should be able to define a monthly budget.

Example:

```text
Monthly budget: ₹30,000

Food:          ₹8,000
Transport:     ₹5,000
Shopping:      ₹5,000
Entertainment: ₹3,000
Bills:         ₹7,000
Other:         ₹2,000
```

The sum of category budgets does not necessarily have to equal the monthly budget.

The application should clearly show:

- Total monthly budget.
- Category allocation.
- Unallocated amount.

Example:

```text
Monthly budget = ₹30,000
Category budgets = ₹28,000
Unallocated = ₹2,000
```

---

# 7. Default Categories

Provide default categories such as:

- Food
- Transport
- Shopping
- Entertainment
- Bills
- Healthcare
- Education
- Groceries
- Travel
- Other

Users should also be able to create custom categories.

Examples:

- Pet Care
- Subscriptions
- Fitness
- Coffee

---

# 8. Category Budget Rules

Each category can have its own monthly budget.

Example:

```text
Food budget = ₹5,000
```

If the user spends ₹500:

```text
Spent = ₹500
Remaining = ₹4,500
```

If the user spends another ₹1,000:

```text
Total Food spending = ₹1,500
Remaining = ₹3,500
```

The remaining balance must always be calculated as:

```text
Category Budget - Total Category Spending For That Month
```

---

# 9. Expense Creation

The user should be able to add an expense.

### Required fields

- Amount
- Category
- Payment method
- Date
- Description

### Optional fields

- Notes
- Merchant
- Tags

### Initial payment methods

- Cash
- UPI
- Card

Example:

```text
Amount: ₹350
Category: Food
Payment: UPI
Description: Lunch
Date: Today
```

---

# 10. Expense Validation

Amount must:

- Be greater than zero.
- Contain a valid numeric value.
- Support decimal values where appropriate.
- Not contain invalid characters.

Examples:

```text
₹350       -> valid
₹350.50    -> valid
₹0         -> invalid
₹-100      -> invalid
"abc"      -> invalid
```

The backend must perform validation even if the frontend already validates it.

Never trust frontend validation alone.

---

# 11. Payment Method Rules

Allowed values initially:

```text
CASH
UPI
CARD
```

Examples:

```text
Cash           -> valid
UPI            -> valid
Card           -> valid
Bank Transfer  -> invalid initially
```

The architecture should allow additional payment methods to be added later.

---

# 12. Expense Scenarios

## Scenario A — Normal expense

```text
Food budget = ₹3,000
Existing spending = ₹500
New expense = ₹350

New spending = ₹850
Remaining = ₹2,150
```

## Scenario B — Expense crosses budget

```text
Food budget = ₹3,000
Existing spending = ₹2,700
New expense = ₹350

New spending = ₹3,050
Remaining = -₹50
```

The application should clearly indicate that the category is over budget by ₹50.

## Scenario C — Zero expense

```text
Food budget = ₹3,000
Existing spending = ₹3,000
New expense = ₹0
```

A zero-value expense must be rejected.

## Scenario D — Already at budget

```text
Food budget = ₹3,000
Existing spending = ₹3,000
New expense = ₹100

Remaining = -₹100
```

Show an over-budget state.

---

# 13. Budget Status

Calculate:

```text
remaining_percentage =
remaining_budget / category_budget * 100
```

Use these conceptual states:

| Status | Remaining percentage |
|---|---:|
| HEALTHY | More than 75% |
| POSITIVE | More than 50% |
| CAUTION | More than 25% |
| LOW | 0% to 25% |
| EXCEEDED | Less than 0% |

The thresholds should be configurable rather than hardcoded throughout the application.

Handle a zero category budget safely to avoid division-by-zero errors.

---

# 14. Friendly Notifications

After successfully adding an expense, generate a notification.

Example:

```text
Expense:
₹350

Category:
Food

Payment:
UPI

Category budget:
₹3,000

Previous spending:
₹850

New spending:
₹1,200

Remaining:
₹1,800
```

Possible notification:

> "₹350 just joined your food adventure! 🍜 You've still got ₹1,800 left in your food budget."

Another possible original message:

> "Your taste buds had a ₹350 moment 😋 Your food budget still has ₹1,800 waiting for you."

The wording must be original and must not copy another company's notification text.

---

# 15. Dynamic Message Requirement

Spendly should not simply display the same message repeatedly.

Messages should be:

- Context-aware.
- Varied.
- Friendly.
- Playful.
- Concise.
- Relevant to the category.
- Relevant to spending level.
- Relevant to remaining balance.

The system should combine:

- Expense amount.
- Category.
- Previous spending.
- New spending.
- Remaining budget.
- Remaining percentage.
- Payment method where useful.
- Budget status.
- Recent message history.

---

# 16. Message Context Examples

### Healthy budget

```text
Food budget = ₹3,000
Remaining = ₹2,700
```

Possible style:

> "Your food budget is cruising nicely! 🍜"

### Caution

```text
Food budget = ₹3,000
Remaining = ₹1,200
```

Possible style:

> "Your food budget is getting a little lighter. Maybe give the wallet a breather? 👀"

### Low budget

```text
Food budget = ₹3,000
Remaining = ₹100
```

Possible style:

> "Only ₹100 left in your food budget. Those cravings might need some negotiation! 😅"

### Over budget

```text
Food budget = ₹3,000
Remaining = -₹500
```

Possible style:

> "Oops! Your food budget is ₹500 over. Time to put the wallet on a tiny vacation. 😅"

---

# 17. AI Message Generation

Eventually integrate an AI model.

The AI receives structured context such as:

```json
{
  "category": "Food",
  "expense_amount": 350,
  "category_budget": 3000,
  "previous_spending": 850,
  "new_total_spending": 1200,
  "remaining_balance": 1800,
  "remaining_percentage": 60,
  "payment_method": "UPI",
  "budget_status": "positive"
}
```

The AI should generate only the message text.

The AI must never be allowed to modify:

- Expense amount.
- Budget.
- Remaining amount.
- Transaction data.
- Category.
- Payment method.

Python remains the source of truth.

---

# 18. AI Fallback

If the AI API:

- Fails.
- Times out.
- Is unavailable.
- Exceeds a usage limit.
- Returns invalid output.

Spendly must still work.

Fallback:

```text
AI message generation
        |
        | failure
        v
Local Python message generator
        |
        v
Notification
```

---

# 19. Message Repetition

Spendly should maintain recent message history.

Do not show the exact same notification repeatedly.

For example:

```text
Message 1:
"Your food budget is looking healthy! 🍜"

Message 2:
"₹350 just joined today's food adventure! 😋"

Message 3:
"Your wallet still has ₹1,800 for food. Keep enjoying! 🎉"
```

Avoid immediately reusing Message 1.

Maintain configurable recent-message history, for example:

```text
last 10 messages
```

Avoid recently used messages where possible.

If the available pool becomes too small, older messages can become eligible again.

---

# 20. Notification Rule

Only send the expense notification after the expense has been successfully saved.

Correct order:

```text
Validate expense
      ↓
Calculate balance
      ↓
Save expense
      ↓
Generate message
      ↓
Send notification
```

Do not send a notification if:

- Database write fails.
- Validation fails.
- Authentication fails.
- Expense creation fails.

---

# 21. Edit Expense

Users should be able to edit an expense.

Example:

Original:

```text
Food
₹500
UPI
```

Change to:

```text
Food
₹300
UPI
```

The category totals must be recalculated.

If the category changes:

```text
Food
₹500
```

to:

```text
Transport
₹500
```

both category balances must update.

---

# 22. Delete Expense

Users should be able to delete an expense.

Before deletion, ask for confirmation.

Example:

> "Delete this ₹500 Food expense?"

If confirmed:

- Delete expense.
- Recalculate category totals.
- Recalculate monthly totals.

---

# 23. Expense History

Display expenses in reverse chronological order.

Example:

```text
Today

₹350  Food       UPI
₹120  Transport  Cash
₹800  Shopping   Card

Yesterday

₹250  Food       UPI
```

Allow filtering by:

- Date.
- Category.
- Payment method.
- Amount range.

---

# 24. Dashboard

Main dashboard should display:

- Monthly budget.
- Total spent.
- Remaining monthly budget.
- Budget utilization percentage.
- Category summary.
- Payment method summary.
- Recent expenses.

Example:

```text
Monthly Budget
₹30,000

Spent
₹18,450

Remaining
₹11,550

Used
61.5%
```

---

# 25. Category Dashboard

Example:

```text
Food
Budget: ₹5,000
Spent: ₹3,200
Remaining: ₹1,800
Used: 64%

Transport
Budget: ₹4,000
Spent: ₹1,200
Remaining: ₹2,800
Used: 30%
```

---

# 26. Payment Method Analytics

Calculate:

- Total Cash spending.
- Total UPI spending.
- Total Card spending.

Example:

```text
Cash: ₹3,500
UPI: ₹8,250
Card: ₹6,700
```

Allow filtering by month.

---

# 27. Month Handling

Expenses must belong to a month.

Examples:

```text
September 2026
October 2026
November 2026
```

Do not mix expenses from different months when calculating monthly category balances.

Store the relevant month explicitly, for example:

```text
2026-10
```

---

# 28. Month Reset

When a new month starts:

- Previous month's expenses remain available in history.
- Current month's category budgets should be loaded.
- Previous month's spending must not carry into the new month's spending calculation.

Example:

```text
September Food:
Budget = ₹5,000
Spent = ₹4,500

October Food:
Budget = ₹5,000
Spent = ₹0
```

October remaining:

```text
₹5,000
```

---

# 29. Previous Month Data

Users should be able to view previous months.

Selecting a month should display that month's:

- Budget.
- Expenses.
- Category spending.
- Remaining amounts.
- Payment method breakdown.

---

# 30. Firestore Data Model

Suggested structure:

```text
users/{userId}

users/{userId}/categories/{categoryId}

users/{userId}/budgets/{budgetId}

users/{userId}/expenses/{expenseId}

users/{userId}/monthly_summaries/{monthId}

users/{userId}/notification_history/{notificationId}
```

Example expense:

```json
{
  "amount": 350,
  "category_id": "food",
  "category_name": "Food",
  "payment_method": "UPI",
  "description": "Lunch",
  "expense_date": "...",
  "month": "2026-10",
  "created_at": "...",
  "updated_at": "..."
}
```

---

# 31. Firestore Security

Users must only access their own data.

Never allow:

```text
User A -> User B's data
```

Use Firebase Authentication and appropriate authorization.

The backend must also verify the authenticated user's identity.

Do not rely only on frontend restrictions.

---

# 32. Firestore Scalability

Design queries efficiently.

Do not download every expense ever recorded by a user just to calculate the current dashboard.

Use:

- Month filtering.
- Category filtering.
- Appropriate indexes.
- Summary documents where useful.

The system should be designed to scale to many users.

---

# 33. AWS Architecture

Production architecture:

```text
Flutter
    |
    | HTTPS
    v
API Gateway
    |
    v
AWS Lambda
    |
    v
Python / FastAPI logic
    |
    +----> Firebase Auth
    |
    +----> Firestore
    |
    +----> Firebase Cloud Messaging
```

CloudWatch should be used for:

- Logs.
- Errors.
- Debugging.
- Monitoring.

---

# 34. Local Development

Do not start with AWS.

First make everything work locally.

Recommended local flow:

```text
Flutter
    |
    v
Local FastAPI
    |
    v
Firebase development environment / Emulator
```

Every major feature must be tested locally before deployment.

---

# 35. Local Testing Requirement

For every feature, provide:

1. What we are building.
2. Why we need it.
3. Files to create/change.
4. Code.
5. How to run it.
6. Expected output.
7. Test cases.
8. Expected results.
9. Common errors.
10. How to debug them.

Do not just say "run the application."

Give explicit test scenarios.

---

# 36. Python Unit Tests

Use `pytest`.

Write tests for:

- Valid expenses.
- Zero expenses.
- Negative expenses.
- Category budgets.
- Remaining balance.
- Over-budget scenarios.
- Month calculations.
- Payment methods.
- Message generation.
- Message repetition.
- Invalid inputs.

Example:

```text
Budget = ₹3,000
Expense = ₹500
Expected remaining = ₹2,500
```

Another:

```text
Budget = ₹3,000
Expense = ₹3,500
Expected remaining = -₹500
```

---

# 37. API Testing

FastAPI should eventually provide endpoints such as:

```text
POST   /expenses
GET    /expenses
GET    /expenses/{expense_id}
PUT    /expenses/{expense_id}
DELETE /expenses/{expense_id}

POST   /categories
GET    /categories
PUT    /categories/{category_id}
DELETE /categories/{category_id}

POST   /budgets
GET    /budgets

GET    /dashboard
GET    /summary
```

Test using:

- FastAPI Swagger UI.
- pytest.
- HTTP testing tools.

Authentication endpoints can be handled through Firebase Authentication rather than duplicating password handling in FastAPI.

---

# 38. Error Handling

Handle errors gracefully.

Examples:

- Invalid amount.
- Missing category.
- Invalid payment method.
- Unauthorized request.
- Expense not found.
- Category not found.
- Database unavailable.
- Notification failure.
- AI API failure.
- Network failure.

Never expose internal stack traces to users.

---

# 39. Offline / Network Failure

If the mobile application loses internet connectivity:

- Show a friendly error.
- Do not pretend the expense was saved.
- Avoid duplicate submissions.
- Clearly communicate the state to the user.

If offline support is eventually implemented, distinguish:

```text
Pending
Synced
Failed
```

---

# 40. Duplicate Expense Protection

Prevent accidental duplicate expense submissions.

Example:

User taps "Save Expense" twice.

Do not create two identical expenses accidentally.

Consider:

- Disabling the save button temporarily.
- Request IDs / idempotency keys.
- Backend duplicate protection.

---

# 41. Currency

Initial currency:

```text
INR (₹)
```

The architecture should eventually allow other currencies.

Do not hardcode `₹` throughout business logic.

Use a currency configuration.

---

# 42. Date and Time

Handle dates carefully.

- Store timestamps consistently.
- Display dates in the user's local timezone.
- Monthly calculations must use the user's intended local month.
- Avoid timezone-related bugs around month boundaries.

---

# 43. User Experience

The application should be simple and friendly.

Primary screens:

1. Splash.
2. Login.
3. Register.
4. Dashboard.
5. Add Expense.
6. Expense History.
7. Category Details.
8. Budget Setup.
9. Monthly Summary.
10. Settings.
11. Profile.

---

# 44. Add Expense UX

The Add Expense screen should make the common action extremely quick.

Fields:

```text
Amount
Category
Payment method
Date
Description
```

Suggested flow:

```text
Enter amount
    ↓
Choose category
    ↓
Choose payment method
    ↓
Optional description
    ↓
Save Expense
```

After success:

- Show confirmation.
- Update dashboard.
- Send notification.

---

# 45. Notification UX

Example notification:

Title:

```text
Food budget update 🍜
```

Body:

```text
₹350 spent. You've got ₹1,800 left in your Food budget!
```

Another:

Title:

```text
Your wallet noticed 👀
```

Body:

```text
You're ₹250 away from your Food budget limit.
```

Notifications should not expose unnecessary sensitive information on a locked screen.

Provide notification settings later so users can control them.

---

# 46. Settings

Settings should eventually include:

- Currency.
- Notification preferences.
- Message tone.
- Monthly budget.
- Categories.
- Theme.
- Account.
- Logout.
- Delete account.

---

# 47. Spendly Message Personality

Spendly's messaging personality should be:

- Friendly.
- Playful.
- Short.
- Positive.
- Occasionally humorous.
- Never insulting.
- Never judgmental.
- Never shaming.
- Never manipulative.

Bad:

> "You wasted ₹500 again!"

Good:

> "₹500 spent on Food. Your Food budget still has ₹1,200 left. 😊"

The goal is to help the user understand spending without making them feel guilty.

---

# 48. AI Safety

AI-generated messages must:

- Never invent balances.
- Never invent transactions.
- Never change numbers.
- Never give financial advice.
- Never encourage irresponsible spending.
- Never shame the user.
- Never reveal another user's data.

The backend should calculate financial facts first.

The AI should receive only the necessary context.

Validate AI output before displaying it.

---

# 49. AI Cost Control

AI should not be called unnecessarily.

Use:

- Short prompts.
- Short output limits.
- Appropriate model selection.
- Timeouts.
- Retry limits.
- Fallback generator.
- Usage limits.

The application must remain functional when AI is unavailable.

Allow AI messaging to be disabled through configuration.

---

# 50. Security Requirements

Never:

- Hardcode API keys.
- Commit secrets to Git.
- Expose AWS credentials.
- Expose Firebase service account credentials.
- Store passwords manually.
- Trust frontend validation.
- Expose internal errors.

Use:

- Environment variables locally.
- Secret management in production.
- Authentication.
- Authorization.
- HTTPS.
- Firestore security rules where applicable.
- AWS IAM least privilege.

---

# 51. Git Requirements

Create a Git repository.

Use a proper `.gitignore`.

Never commit:

```text
.env
credentials
service account JSON files
API keys
build files
unnecessary IDE-specific files
```

Use meaningful commits.

Examples:

```text
Initial project setup
Add budget calculation
Add expense model
Add Firestore integration
Add expense API
Add authentication
Add notification system
```

---

# 52. Suggested Project Structure

```text
Spendly/
│
├── backend/
│   │
│   ├── app/
│   │   ├── main.py
│   │   │
│   │   ├── routes/
│   │   │   ├── expenses.py
│   │   │   ├── budgets.py
│   │   │   ├── categories.py
│   │   │   ├── dashboard.py
│   │   │   └── users.py
│   │   │
│   │   ├── services/
│   │   │   ├── expense_service.py
│   │   │   ├── budget_service.py
│   │   │   ├── message_service.py
│   │   │   └── notification_service.py
│   │   │
│   │   ├── models/
│   │   │   ├── expense.py
│   │   │   ├── budget.py
│   │   │   └── category.py
│   │   │
│   │   ├── utils/
│   │   │   ├── calculations.py
│   │   │   └── validators.py
│   │   │
│   │   └── config.py
│   │
│   ├── tests/
│   │   ├── test_expenses.py
│   │   ├── test_budgets.py
│   │   ├── test_calculations.py
│   │   └── test_messages.py
│   │
│   ├── requirements.txt
│   └── .env.example
│
├── frontend/
│   │
│   └── spendly/
│       ├── lib/
│       │   ├── screens/
│       │   ├── widgets/
│       │   ├── models/
│       │   ├── services/
│       │   └── utils/
│       │
│       └── pubspec.yaml
│
├── docs/
│
├── .gitignore
│
└── README.md
```

---

# 53. Development Phases

## Phase 1 — Python Fundamentals

Learn and implement:

- Variables.
- Functions.
- Conditions.
- Lists.
- Dictionaries.
- Modules.
- Exceptions.

Build basic expense calculations.

## Phase 2 — Python Business Logic

Implement:

- Category budgets.
- Expenses.
- Remaining balance.
- Percentages.
- Budget status.
- Payment methods.

## Phase 3 — Dynamic Local Message Generator

Implement:

- Contextual messages.
- Multiple templates.
- Recent message tracking.
- Fallback messages.

## Phase 4 — Automated Tests

Use pytest.

Test all financial calculations.

## Phase 5 — FastAPI

Build REST API.

Test using Swagger UI.

## Phase 6 — Firebase

Integrate:

- Firebase Authentication.
- Firestore.

Use emulator/local testing where possible.

## Phase 7 — Flutter

Build:

- Login.
- Dashboard.
- Add Expense.
- History.
- Budget screens.

## Phase 8 — FCM Notifications

Send expense notifications.

## Phase 9 — AI Message Generator

Add AI only after the core application works.

Implement:

- AI generator.
- Local fallback.
- Usage limits.

## Phase 10 — AWS

Deploy Python backend using:

- API Gateway.
- Lambda.
- CloudWatch.

## Phase 11 — Security

Perform:

- Authentication testing.
- Authorization testing.
- Firestore security testing.
- API security testing.
- Secret management.

## Phase 12 — Production Testing

Test:

- Multiple users.
- Large expense history.
- Network failures.
- Duplicate requests.
- Invalid inputs.
- Notification failures.
- AI failures.

## Phase 13 — Android Release

Build Flutter Android App Bundle.

Test release build.

Prepare Play Store listing.

---

# 54. Google Play Store Requirements

Before release, prepare:

- App name.
- App icon.
- Screenshots.
- App description.
- Privacy Policy.
- Data Safety information.
- Account deletion functionality.
- Content declarations.
- Notification permissions.
- Required Android permissions.

---

# 55. Complete Test Scenarios

## Test 1 — Normal calculation

```text
Budget = ₹3,000
Expense = ₹500
Expected remaining = ₹2,500
```

## Test 2 — Exactly reaches budget

```text
Budget = ₹3,000
Expense = ₹3,000
Expected remaining = ₹0
```

## Test 3 — Exceeds budget

```text
Budget = ₹3,000
Expense = ₹3,500
Expected remaining = -₹500
```

## Test 4 — Zero expense

```text
Expense = ₹0
Expected = Validation error
```

## Test 5 — Negative expense

```text
Expense = -₹100
Expected = Validation error
```

## Test 6 — Valid payment method

```text
Payment method = UPI
Expected = Success
```

## Test 7 — Invalid payment method

```text
Payment method = Bitcoin
Expected = Validation error
```

## Test 8 — Edit expense amount

Original:

```text
Food ₹500
```

Change to:

```text
Food ₹300
```

Expected:

```text
Food total decreases by ₹200
```

## Test 9 — Change category

Original:

```text
Food ₹500
```

Change to:

```text
Transport ₹500
```

Expected:

```text
Food total decreases by ₹500
Transport total increases by ₹500
```

## Test 10 — Delete expense

Expected:

```text
Expense removed
Totals updated
```

## Test 11 — Unauthorized data access

User A attempts to access User B's expense.

Expected:

```text
Unauthorized
```

## Test 12 — AI unavailable

Expected:

```text
Local message generator is used
```

## Test 13 — Notification unavailable

Expected:

```text
Expense remains saved
```

## Test 14 — Database unavailable

Expected:

```text
Expense is not falsely reported as saved
```

## Test 15 — Double tap

User taps Save twice.

Expected:

```text
No accidental duplicate transaction
```

## Test 16 — New month

Expected:

```text
Previous month remains intact
New month starts with its appropriate budget
```

## Test 17 — No expenses in category

Expected:

```text
Spent = ₹0
```

## Test 18 — Category budget is zero

Expected:

```text
No division-by-zero crash
```

## Test 19 — Very large expense

Expected:

```text
Application handles it without crashing
```

## Test 20 — Decimal expense

```text
Expense = ₹350.50
```

Expected:

```text
Correct calculation
```

---

# 56. Beginner-Friendly Teaching Requirements

The developer/AI assistant should remember that this is a learning project.

Do not assume the developer understands:

- APIs.
- REST.
- HTTP.
- FastAPI.
- Firebase.
- Firestore.
- AWS.
- Lambda.
- Flutter.
- Authentication.
- Async programming.
- Cloud deployment.

Explain concepts in simple language before introducing them.

For code:

- Explain important sections.
- Explain why the code exists.
- Avoid unnecessary theory.
- Use small examples.
- Do not overwhelm the learner.

---

# 57. Incremental Development Rule

Do **not** generate the entire application at once.

Work in small checkpoints.

For every checkpoint:

1. Explain the goal.
2. Explain why it is needed.
3. Tell exactly which files to create/change.
4. Provide the code.
5. Explain the important parts.
6. Tell exactly how to run it locally.
7. Give expected output.
8. Give 2–5 tests.
9. Give common errors and fixes.
10. Wait for confirmation before moving to the next checkpoint.

Do not move to AWS until the local application works.

Do not introduce Flutter until the backend fundamentals are understood.

Do not introduce AI until the core expense calculation and notification system works.

---

# 58. Current Development Status

The current learner environment is:

- Operating system: Windows.
- Python installed.
- Kiro used as the code editor.
- Python extension installed.
- Python code successfully runs in the terminal.
- Git is part of the planned setup.
- Spendly project folder created.
- `backend/app` created.
- Basic Python budget calculation has been tested.
- Dynamic message experimentation has started.

Current project structure:

```text
Project/
└── Spendly/
    └── backend/
        └── app/
```

---

# 59. Immediate Next Development Goal

Do not restart the project.

Do not recreate the folders.

Build a robust financial calculation function that accepts:

```text
category
monthly_budget
previous_spending
new_expense
payment_method
```

and returns structured data containing:

```text
category
expense
previous_spending
new_total_spending
monthly_budget
remaining_balance
remaining_percentage
budget_status
payment_method
```

Example input:

```text
category = "Food"
monthly_budget = 3000
previous_spending = 850
new_expense = 350
payment_method = "UPI"
```

Expected calculation:

```text
new_total_spending = 1200
remaining_balance = 1800
remaining_percentage = 60%
budget_status = "positive"
```

Then build the friendly message generator on top of this structured result.

Keep the financial calculation completely separate from message generation.

Do not use AI yet.

First make the local Python logic reliable and testable.

---

# 60. Coding Style

Use:

- Clear variable names.
- Small functions.
- Type hints where useful.
- Docstrings where useful.
- Meaningful error messages.
- Modular design.
- Clean separation of responsibilities.

Avoid:

- Unnecessarily complex code.
- Huge functions.
- Global state where avoidable.
- Hardcoded credentials.
- Duplicated logic.
- Unnecessary dependencies.

---

# 61. Final User Experience

The finished Spendly application should feel like a polished personal finance companion rather than a simple CRUD expense app.

Core experience:

```text
User opens Spendly
        ↓
Sees monthly financial overview
        ↓
Adds expense
        ↓
Selects category
        ↓
Selects Cash / UPI / Card
        ↓
Expense is validated
        ↓
Backend calculates updated balance
        ↓
Expense is saved
        ↓
Context-aware message is generated
        ↓
Notification is sent
        ↓
Dashboard updates
```

Example:

User enters:

```text
₹350
Food
UPI
Lunch
```

Spendly calculates:

```text
Food budget: ₹3,000
Previous spending: ₹850
New spending: ₹1,200
Remaining: ₹1,800
Remaining: 60%
```

Then generates an original friendly notification such as:

> "₹350 just joined today's food adventure! 🍜 You've still got ₹1,800 left in your Food budget."

The user should be able to understand their spending without feeling judged.

The priorities are:

1. Correctness.
2. Security.
3. Simplicity.
4. Scalability.
5. Beginner-friendly learning.
6. Good user experience.


---

# 93. Real-World Initial Budget Example

The following is the initial real-world budgeting example supplied for Spendly.

This example must be retained as a reference test case while building the application.

## Monthly Income

```text
Kani Salary = ₹1,08,000
```

## Initial Planned Allocations

| Expense / Category | Planned Amount |
|---|---:|
| Rent | ₹23,200 |
| EB | ₹7,000 |
| Non-Veg | ₹3,000 |
| Vegetables | ₹5,000 |
| Fruits | ₹3,000 |
| Groceries | ₹5,000 |
| Cylinder | ₹1,300 |
| Car Petrol | ₹5,000 |
| Milk | ₹5,000 |
| Amma | ₹15,000 |
| Bike Petrol | ₹6,000 |
| Entertainment | ₹3,000 |
| Kovil | ₹3,000 |
| Medicine | ₹4,000 |
| Gold | ₹10,000 |
| **Final Planned Balance** | **₹9,500** |

The total planned allocations are:

```text
₹98,500
```

Therefore:

```text
Salary          = ₹1,08,000
Planned expenses = ₹98,500
Remaining       = ₹9,500
```

The calculation is:

```text
₹1,08,000 - ₹98,500 = ₹9,500
```

## Spreadsheet-Style Running Balance

The original planning approach tracks the balance after each allocation:

| Expense | Amount | Running Balance |
|---|---:|---:|
| Starting Salary | ₹1,08,000 | ₹1,08,000 |
| Rent | ₹23,200 | ₹84,800 |
| EB | ₹7,000 | ₹77,800 |
| Non-Veg | ₹3,000 | ₹74,800 |
| Vegetables | ₹5,000 | ₹69,800 |
| Fruits | ₹3,000 | ₹66,800 |
| Groceries | ₹5,000 | ₹61,800 |
| Cylinder | ₹1,300 | ₹60,500 |
| Car Petrol | ₹5,000 | ₹55,500 |
| Milk | ₹5,000 | ₹50,500 |
| Amma | ₹15,000 | ₹35,500 |
| Bike Petrol | ₹6,000 | ₹29,500 |
| Entertainment | ₹3,000 | ₹26,500 |
| Kovil | ₹3,000 | ₹23,500 |
| Medicine | ₹4,000 | ₹19,500 |
| Gold | ₹10,000 | ₹9,500 |

## Important Spendly Design Improvement

The spreadsheet above represents a **planned monthly allocation**.

Spendly should distinguish between:

1. **Planned Budget**
2. **Actual Spending**
3. **Remaining Planned Budget**

For example:

```text
Food planned budget = ₹8,000

Actual expenses:
Vegetables = ₹2,000
Fruits     = ₹1,500
Groceries  = ₹2,500

Actual Food spending = ₹6,000
Food remaining       = ₹2,000
```

This distinction is important because setting aside ₹5,000 for groceries does not necessarily mean the user has already spent ₹5,000.

## Initial Spendly Categories

The user's real-world categories should be supported directly.

Examples:

```text
Rent
EB
Non-Veg
Vegetables
Fruits
Groceries
Cylinder
Car Petrol
Milk
Amma
Bike Petrol
Entertainment
Kovil
Medicine
Gold
```

These must not be treated as hardcoded categories.

Users should eventually be able to:

- Add categories.
- Rename categories.
- Disable categories.
- Delete categories where safe.
- Set a monthly planned amount for each category.
- Record multiple actual expenses against each category.

## Example: Planned Amount vs Actual Expense

Suppose:

```text
Groceries planned = ₹5,000
```

During the month:

```text
Expense 1 = ₹1,200
Expense 2 = ₹800
Expense 3 = ₹900
```

Then:

```text
Planned = ₹5,000
Actual spent = ₹2,900
Remaining = ₹2,100
```

If the user then spends ₹2,500 more:

```text
Actual spent = ₹5,400
Remaining = -₹400
```

Spendly should show:

```text
Groceries
Planned: ₹5,000
Spent: ₹5,400
Over budget: ₹400
```

## Payment Methods in the Real-World Example

Every actual expense should support:

```text
Cash
UPI
Card
```

For example:

```text
Groceries
Amount: ₹1,200
Payment: UPI
```

Another transaction could be:

```text
Car Petrol
Amount: ₹2,000
Payment: Card
```

Another:

```text
Kovil
Amount: ₹500
Payment: Cash
```

The planned budget itself does not need a payment method.

Payment method belongs to the **actual transaction**.

## Real-World Dashboard Example

Using the initial salary plan, the Spendly dashboard could show:

```text
October 2026

Income
₹1,08,000

Planned
₹98,500

Planned Balance
₹9,500

Actual Spending
₹XX,XXX

Actual Remaining
₹XX,XXX
```

The `Actual Spending` value should be calculated from real transactions entered by the user.

The `Actual Remaining` value should therefore be:

```text
Income - Actual Spending
```

while category remaining values should be:

```text
Category Planned Budget - Category Actual Spending
```

This allows the user to compare their plan against reality.

## Real-World Test Case

This example must be used during development to test the application.

Initial setup:

```text
Monthly income = ₹1,08,000
```

Category budgets:

```text
Rent          = ₹23,200
EB            = ₹7,000
Non-Veg       = ₹3,000
Vegetables    = ₹5,000
Fruits        = ₹3,000
Groceries     = ₹5,000
Cylinder      = ₹1,300
Car Petrol    = ₹5,000
Milk          = ₹5,000
Amma          = ₹15,000
Bike Petrol   = ₹6,000
Entertainment = ₹3,000
Kovil         = ₹3,000
Medicine      = ₹4,000
Gold          = ₹10,000
```

Expected:

```text
Total planned = ₹98,500
Planned balance = ₹9,500
```

Then add actual expenses one by one and verify that:

- The category's actual spending increases.
- The category's remaining amount decreases.
- The monthly actual spending increases.
- The monthly actual balance decreases.
- The payment-method totals update.
- The notification receives the newly calculated balance.
- No other category's balance changes incorrectly.

## Example Notification From This Real-World Scenario

Suppose:

```text
Groceries budget = ₹5,000
Previous Groceries spending = ₹2,900
New expense = ₹800
Payment = UPI
```

Then:

```text
New Groceries spending = ₹3,700
Groceries remaining = ₹1,300
```

A possible friendly notification is:

> "₹800 added to Groceries 🛒 You still have ₹1,300 in this month's grocery budget. Nice and steady!"

The exact wording should be generated by the dynamic messaging system and should not be permanently hardcoded.

## Important Rule

The ₹9,500 from this example is the **planned balance**, not automatically the user's current cash balance.

Once actual transactions are entered, Spendly should calculate the actual remaining amount independently.

This distinction should be visible in the UI so that users are not confused between:

```text
Planned Balance
```

and

```text
Actual Remaining Balance
```

