const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any Spendly collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      amount: "350.00",
      categoryId: "cat_food",
      categoryName: "Food",
      paymentMethod: "UPI",
      expenseDate: "2026-11-15",
      month: "2026-11",
      description: "Lunch",
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Authenticated user can create, update, and read own profile & settings, but not spoof or add ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Kumar",
      email: "alice@example.com",
      avatarEmoji: "🌿",
      themeMode: "SYSTEM",
      expenseAlertsEnabled: true,
      budgetCautionAlertsEnabled: true,
      overBudgetAlertsEnabled: true,
      friendlyToneEnabled: true,
      rememberMeEnabled: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice K.",
      themeMode: "DARK",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / role escalation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid themeMode
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      themeMode: "NEON",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, update, or delete Alice's financial data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice",
      email: "alice@example.com",
      avatarEmoji: "🌿",
      themeMode: "LIGHT",
      expenseAlertsEnabled: true,
      budgetCautionAlertsEnabled: true,
      overBudgetAlertsEnabled: true,
      friendlyToneEnabled: true,
      rememberMeEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      amount: "500.00",
      categoryId: "cat_1",
      categoryName: "Food",
      paymentMethod: "UPI",
      expenseDate: "2026-11-10",
      month: "2026-11",
      description: "Dinner",
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("users").doc(ALICE_UID).collection("savings_goals").doc("goal_1").set({
      name: "Emergency Fund",
      icon: "🛡️",
      targetAmount: "100000.00",
      savedAmount: "25000.00",
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savings_goals").get());
});

test("Owner CRUD works for categories, budgets, expenses, savings goals, and message history with strict validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const updated = new Date(Date.now() - 1000);

  // Category create + list
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").doc("cat_food").set({
      name: "Food",
      icon: "🍜",
      custom: false,
      active: true,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("categories").get()
  );

  // Monthly budget create + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthly_budgets").doc("2026-11").set({
      month: "2026-11",
      totalIncome: "108000.00",
      notes: "Salary",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("monthly_budgets").doc("2026-11").update({
      totalIncome: "115000.00",
      updatedAt: updated,
    })
  );

  // Category budget create + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("category_budgets").doc("2026-11_cat_food").set({
      categoryId: "cat_food",
      categoryName: "Food",
      month: "2026-11",
      plannedAmount: "8000.00",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Expense create + query by month + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").set({
      amount: "350.50",
      categoryId: "cat_food",
      categoryName: "Food",
      paymentMethod: "UPI",
      expenseDate: "2026-11-12",
      month: "2026-11",
      description: "Lunch",
      merchant: "Cafe",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .where("month", "==", "2026-11")
      .get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_1").update({
      amount: "420.00",
      updatedAt: updated,
    })
  );

  // Reject invalid payment method and future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_bad").set({
      amount: "100.00",
      categoryId: "cat_food",
      categoryName: "Food",
      paymentMethod: "CRYPTO",
      expenseDate: "2026-11-12",
      month: "2026-11",
      description: "Invalid",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("expenses").doc("exp_future").set({
      amount: "100.00",
      categoryId: "cat_food",
      categoryName: "Food",
      paymentMethod: "CASH",
      expenseDate: "2026-11-12",
      month: "2026-11",
      description: "Tampered timestamp",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: created,
    })
  );

  // Savings goal create + update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings_goals").doc("goal_trip").set({
      name: "Vacation Fund",
      icon: "✈️",
      targetAmount: "50000.00",
      savedAmount: "10000.00",
      targetMonth: "2027-06",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savings_goals").doc("goal_trip").update({
      savedAmount: "15000.00",
      updatedAt: updated,
    })
  );

  // Message history create (append-only, updates denied)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("message_history").doc("msg_1").set({
      title: "Food budget update 🍜",
      body: "₹350.50 logged for Food.",
      categoryName: "Food",
      budgetStatus: "HEALTHY",
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("message_history").doc("msg_1").update({
      title: "Tampered",
    })
  );
});
