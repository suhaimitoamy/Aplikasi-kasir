const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_owner_123";
const BOB_UID = "bob_other_456";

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

function validMenuPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    name: "Sebring Pedas Daun Jeruk",
    category: "SEBRING",
    price: 5000,
    available: true,
    sortOrder: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTransactionPayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    items: [
      {
        menuItemId: "item_1",
        name: "Sebring Pedas Daun Jeruk",
        category: "SEBRING",
        unitPrice: 5000,
        quantity: 2,
        subtotal: 10000,
      },
      {
        menuItemId: "item_2",
        name: "Es Kopi Susu Gula Aren",
        category: "KOPI",
        unitPrice: 8000,
        quantity: 1,
        subtotal: 8000,
      },
    ],
    totalAmount: 18000,
    totalQuantity: 3,
    paidAmount: 20000,
    changeAmount: 2000,
    dateKey: "2026-12-03",
    monthKey: "2026-12",
    yearKey: "2026",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

// --- UNAUTHENTICATED ACCESS DENIAL ---

test("Unauthenticated user cannot read or write menuItems or transactions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("menuItems").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("menuItems")
      .doc("item_1")
      .set(validMenuPayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("tx_1")
      .set(validTransactionPayload(ALICE_UID))
  );
});

// --- MENU ITEMS: OWNER CRUD, PARTIAL UPDATE & VALIDATION ---

test("Owner can create, list, partially update, and delete menuItems", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const menuRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("menuItems");

  // List on empty subcollection succeeds (mirrors Kotlin observeMenuItems)
  await assertSucceeds(menuRef.orderBy("sortOrder").get());

  // Create valid item (no @DocumentId `id` field)
  await assertSucceeds(menuRef.doc("menu_1").set(validMenuPayload(ALICE_UID)));

  // Partial update mutable fields while preserving createdAt and userId
  await assertSucceeds(
    menuRef.doc("menu_1").update({
      name: "Sebring Extra Pedas",
      category: "SEBRING",
      price: 6000,
      available: true,
      sortOrder: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List after creation succeeds
  await assertSucceeds(menuRef.orderBy("sortOrder").get());

  // Delete succeeds
  await assertSucceeds(menuRef.doc("menu_1").delete());
});

test("MenuItem rejects ghost fields, id field, invalid category, future timestamp, and immutable field mutation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const menuRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("menuItems");

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    menuRef.doc("menu_bad_id").set({
      ...validMenuPayload(ALICE_UID),
      id: "menu_bad_id",
    })
  );

  // Reject shadow/ghost field
  await assertFails(
    menuRef.doc("menu_ghost").set({
      ...validMenuPayload(ALICE_UID),
      isAdmin: true,
    })
  );

  // Reject invalid category casing
  await assertFails(
    menuRef
      .doc("menu_cat")
      .set(validMenuPayload(ALICE_UID, { category: "sebring" }))
  );

  // Reject future timestamp
  await assertFails(
    menuRef.doc("menu_future").set(
      validMenuPayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
        updatedAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Reject price below minimum
  await assertFails(
    menuRef.doc("menu_price").set(validMenuPayload(ALICE_UID, { price: 0 }))
  );

  // Create valid doc, then reject createdAt mutation
  await assertSucceeds(menuRef.doc("menu_ok").set(validMenuPayload(ALICE_UID)));
  await assertFails(
    menuRef.doc("menu_ok").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

// --- TRANSACTIONS: OWNER CRUD, MATH INTEGRITY & RECAP QUERIES ---

test("Owner can create, query, update note, and delete transactions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");

  // List empty transactions collection succeeds (mirrors Kotlin observeTransactions)
  await assertSucceeds(txRef.orderBy("createdAt", "desc").get());

  // Create without optional note
  await assertSucceeds(
    txRef.doc("tx_1").set(validTransactionPayload(ALICE_UID))
  );

  // Create with optional note
  await assertSucceeds(
    txRef
      .doc("tx_2")
      .set(validTransactionPayload(ALICE_UID, { note: "Pedas sedang" }))
  );

  // Update note only succeeds
  await assertSucceeds(
    txRef.doc("tx_1").update({
      note: "Bungkus terpisah",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject mutating totalAmount on existing transaction
  await assertFails(
    txRef.doc("tx_1").update({
      totalAmount: 1000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete (void) succeeds
  await assertSucceeds(txRef.doc("tx_1").delete());
});

test("Transaction rejects mismatched changeAmount, underpayment, empty items, invalid dateKey, and ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const txRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("transactions");

  // Wrong changeAmount math
  await assertFails(
    txRef
      .doc("tx_bad_change")
      .set(validTransactionPayload(ALICE_UID, { changeAmount: 9999 }))
  );

  // Underpayment (paidAmount < totalAmount)
  await assertFails(
    txRef.doc("tx_underpaid").set(
      validTransactionPayload(ALICE_UID, {
        paidAmount: 10000,
        changeAmount: -8000,
      })
    )
  );

  // Empty items list
  await assertFails(
    txRef
      .doc("tx_empty_items")
      .set(validTransactionPayload(ALICE_UID, { items: [] }))
  );

  // Invalid dateKey format
  await assertFails(
    txRef
      .doc("tx_bad_date")
      .set(validTransactionPayload(ALICE_UID, { dateKey: "03-12-2026" }))
  );

  // Null optional note must be omitted, not sent as null
  await assertFails(
    txRef
      .doc("tx_null_note")
      .set(validTransactionPayload(ALICE_UID, { note: null }))
  );
});

// --- CROSS-USER ISOLATION ---

test("Another signed-in user cannot read, list, create, update, or delete owner data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("menuItems")
      .doc("alice_menu")
      .set(validMenuPayload(ALICE_UID));
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("alice_tx")
      .set(validTransactionPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("menuItems").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("menuItems")
      .doc("alice_menu")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("menuItems")
      .doc("alice_menu")
      .update({ price: 100, updatedAt: new Date(Date.now() - 1000) })
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("menuItems")
      .doc("spoofed")
      .set(validMenuPayload(ALICE_UID))
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("transactions").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("transactions")
      .doc("alice_tx")
      .delete()
  );
});

// --- EXPENSES: OWNER CRUD, VALIDATION & CROSS-USER ISOLATION ---

function validExpensePayload(userId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId,
    title: "Kerupuk Sebring Mentah 2kg",
    category: "BAHAN_SEBRING",
    amount: 32000,
    dateKey: "2026-12-03",
    monthKey: "2026-12",
    yearKey: "2026",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Owner can create, list, update, and delete expenses; invalid payloads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const expRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("expenses");

  // List on empty subcollection succeeds (mirrors Kotlin observeExpenses)
  await assertSucceeds(expRef.orderBy("createdAt", "desc").get());

  // Create without optional note
  await assertSucceeds(expRef.doc("exp_1").set(validExpensePayload(ALICE_UID)));

  // Create with optional note
  await assertSucceeds(
    expRef
      .doc("exp_2")
      .set(validExpensePayload(ALICE_UID, { category: "CUP_KEMASAN", title: "Cup Kopi 16oz", note: "Toko plastik pasar" }))
  );

  // Partial update allowed fields
  await assertSucceeds(
    expRef.doc("exp_1").update({
      title: "Kerupuk Sebring Mentah 3kg",
      amount: 45000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field & null note & invalid category & immutable dateKey update
  await assertFails(
    expRef.doc("exp_ghost").set({ ...validExpensePayload(ALICE_UID), ghost: true })
  );
  await assertFails(
    expRef.doc("exp_null_note").set(validExpensePayload(ALICE_UID, { note: null }))
  );
  await assertFails(
    expRef.doc("exp_bad_cat").set(validExpensePayload(ALICE_UID, { category: "INVALID" }))
  );
  await assertFails(
    expRef.doc("exp_1").update({
      dateKey: "2026-12-04",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Delete succeeds
  await assertSucceeds(expRef.doc("exp_1").delete());
});

test("Unauthenticated and other users cannot read or write expenses", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context
      .firestore()
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("alice_exp")
      .set(validExpensePayload(ALICE_UID));
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("expenses").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("alice_exp")
      .delete()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("expenses")
      .doc("spoof_exp")
      .set(validExpensePayload(ALICE_UID))
  );
});

test("MenuItem supports optional bounded imageBase64 thumbnail and rejects oversized or null values", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const menuRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("menuItems");

  // Create with valid compact Base64 thumbnail
  await assertSucceeds(
    menuRef
      .doc("menu_with_img")
      .set(validMenuPayload(ALICE_UID, { imageBase64: "iVBORw0KGgoAAAANSUhEUg==" }))
  );

  // Update thumbnail
  await assertSucceeds(
    menuRef.doc("menu_with_img").update({
      imageBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject null imageBase64 (must be omitted or deleted)
  await assertFails(
    menuRef
      .doc("menu_null_img")
      .set(validMenuPayload(ALICE_UID, { imageBase64: null }))
  );

  // Reject oversized imageBase64 (> 150000 chars)
  await assertFails(
    menuRef
      .doc("menu_huge_img")
      .set(validMenuPayload(ALICE_UID, { imageBase64: "A".repeat(150001) }))
  );
});


