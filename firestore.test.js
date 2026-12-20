const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(db.collection(`users/${ALICE_UID}/orders`).get());
  await assertFails(db.collection(`users/${ALICE_UID}/clients`).get());
  await assertFails(db.doc(`users/${ALICE_UID}`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/clients/c1`).set({ name: "Odonto", createdAt: now, updatedAt: now })
  );
});

test("Owner can create, update, and list profile, client, order, schedule, and expense", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  // Profile
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Vinicius",
      labName: "LabPrótese",
      email: "vinicius@example.com",
      dailyGoalMinutes: 480,
      commissionPercent: 10,
      nextOrderSeq: 101,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}`).update({ nextOrderSeq: 102, updatedAt: updated })
  );

  // Client
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/clients/client_1`).set({
      name: "Consultório Odonto Cli",
      contactName: "Dr. Hugo",
      phone: "11999990000",
      email: "odonto@example.com",
      address: "Av. Paulista, 100",
      notes: "Cor preferida A2",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/clients`).get());

  // Order
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/orders/order_1`).set({
      fichaCode: "00101-1",
      clientId: "client_1",
      clientName: "Consultório Odonto Cli",
      patientName: "Maria Silva",
      serviceType: "Coroa Zircônia",
      toothShade: "A2",
      stage: "RECEBIDO",
      status: "ABERTO",
      valueCents: 35000,
      paid: false,
      collaboratorName: "Lucas da Silva",
      dueDateIso: "2026-12-22",
      dueTime: "16:00",
      completedDateIso: "",
      notes: "Urgente",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/orders/order_1`).update({
      stage: "ENTREGUE",
      status: "FATURADO",
      paid: true,
      completedDateIso: "2026-12-20",
      updatedAt: updated,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/orders`).get());

  // Schedule
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/schedule/2026-12-20_lucas`).set({
      collaboratorName: "Lucas da Silva",
      dateIso: "2026-12-20",
      minutes: 354,
      notes: "Produção de zircônia",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/schedule`).get());

  // Expense
  await assertSucceeds(
    db.doc(`users/${ALICE_UID}/expenses/exp_1`).set({
      title: "Bloco de Zircônia",
      category: "MATERIAL",
      amountCents: 42000,
      dueDateIso: "2026-12-28",
      paid: false,
      notes: "Fornecedor A",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(db.collection(`users/${ALICE_UID}/expenses`).get());
});

test("Cross-user access and invalid/poisoned writes are rejected", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`users/${BOB_UID}/orders/b1`).set({
      fichaCode: "00001-1",
      clientName: "Bob Clinic",
      patientName: "Patient B",
      serviceType: "Prótese",
      stage: "RECEBIDO",
      status: "ABERTO",
      valueCents: 10000,
      paid: false,
      dueDateIso: "2026-12-25",
      createdAt: created,
      updatedAt: created,
    });
  });

  // Cross-user isolation
  await assertFails(aliceDb.doc(`users/${BOB_UID}/orders/b1`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/orders`).get());
  await assertFails(aliceDb.doc(`users/${BOB_UID}/orders/b1`).update({ paid: true, updatedAt: new Date(Date.now() - 1000) }));

  // Unexpected @DocumentId `id` field rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/clients/bad1`).set({
      id: "bad1",
      name: "Bad Client",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Ghost field / privilege escalation rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/clients/bad2`).set({
      name: "Ghost Field",
      isAdmin: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid status enum rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/orders/bad_order`).set({
      fichaCode: "00102-1",
      clientName: "Odonto",
      patientName: "Pat",
      serviceType: "Coroa",
      stage: "RECEBIDO",
      status: "INVALIDO",
      valueCents: 10000,
      paid: false,
      dueDateIso: "2026-12-25",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/clients/future_ts`).set({
      name: "Future",
      createdAt: new Date(Date.now() + 600000),
      updatedAt: new Date(Date.now() + 600000),
    })
  );

  // Negative money rejected
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/expenses/neg`).set({
      title: "Bad",
      category: "MATERIAL",
      amountCents: -50,
      dueDateIso: "2026-12-25",
      paid: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Immutable createdAt mutation rejected
  await assertSucceeds(
    bobDb.doc(`users/${BOB_UID}/clients/bc1`).set({
      name: "Valid",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    bobDb.doc(`users/${BOB_UID}/clients/bc1`).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
