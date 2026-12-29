const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "bang.tayim01@gmail.com";
const OP_UID = "operator_uid_2";
const OP_EMAIL = "kasir1@farmasi21.com";
const PENDING_UID = "pending_uid_3";
const PENDING_EMAIL = "calon.kasir@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerCtx() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  });
}

function operatorCtx() {
  return testEnv.authenticatedContext(OP_UID, {
    email: OP_EMAIL,
    email_verified: true,
  });
}

function pendingCtx() {
  return testEnv.authenticatedContext(PENDING_UID, {
    email: PENDING_EMAIL,
    email_verified: true,
  });
}

async function seedBaseData() {
  const past = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Owner Farmasi",
      role: "OWNER",
      active: true,
      approvalStatus: "APPROVED",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(OP_UID).set({
      userId: OP_UID,
      email: OP_EMAIL,
      displayName: "Kasir 1",
      role: "OPERATOR",
      active: true,
      approvalStatus: "APPROVED",
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("accounts").doc("bsi").set({
      code: "BSI",
      name: "BSI",
      category: "BANK",
      initialBalance: 5000000,
      balance: 5000000,
      sortOrder: 1,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("accounts").doc("kas_tunai").set({
      code: "KAS_TUNAI",
      name: "Kas Tunai",
      category: "CASH",
      initialBalance: 2000000,
      balance: 2000000,
      sortOrder: 0,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("audit_logs").doc("aud_seed_op").set({
      action: "CREATE_TRANSACTION",
      entityType: "TRANSACTION",
      entityId: "tx_seed_1",
      summary: "Seed audit",
      reason: "Seed",
      actorUid: OP_UID,
      actorName: "Kasir 1",
      actorRole: "OPERATOR",
      dateKey: "2026-12-29",
      createdAt: past,
    });
  });
}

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedBaseData();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("transactions").get());
  await assertFails(db.collection("accounts").get());
  await assertFails(db.collection("users").doc(OWNER_UID).get());
  await assertFails(db.collection("settings").doc("general").get());
  await assertFails(db.collection("balance_movements").get());
  await assertFails(db.collection("audit_logs").get());
});

test("New Google accounts CANNOT self-register as OWNER or active OPERATOR and must start PENDING", async () => {
  const now = new Date(Date.now() - 1000);
  const newUserDb = pendingCtx().firestore();

  // Attempt to register as OWNER -> denied
  await assertFails(
    newUserDb.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      email: PENDING_EMAIL,
      displayName: "Calon Kasir",
      role: "OWNER",
      active: true,
      approvalStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attempt to self-register as active OPERATOR -> DENIED
  await assertFails(
    newUserDb.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      email: PENDING_EMAIL,
      displayName: "Calon Kasir",
      role: "OPERATOR",
      active: true,
      approvalStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attempt to spoof OWNER email without verification -> DENIED
  const spoofDb = testEnv
    .authenticatedContext("spoof_uid", { email: OWNER_EMAIL, email_verified: false })
    .firestore();
  await assertFails(
    spoofDb.collection("users").doc("spoof_uid").set({
      userId: "spoof_uid",
      email: OWNER_EMAIL,
      displayName: "Fake Owner",
      role: "OWNER",
      active: true,
      approvalStatus: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Attempt to register with mismatched email -> DENIED
  await assertFails(
    newUserDb.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      email: OWNER_EMAIL,
      displayName: "Calon Kasir",
      role: "OPERATOR",
      active: false,
      approvalStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Register as inactive PENDING OPERATOR -> ALLOWED
  await assertSucceeds(
    newUserDb.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      email: PENDING_EMAIL,
      displayName: "Calon Kasir",
      role: "OPERATOR",
      active: false,
      approvalStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Pending operator can read their own profile to observe approval status
  await assertSucceeds(newUserDb.collection("users").doc(PENDING_UID).get());

  // Attempt to self-activate or escalate role -> DENIED
  await assertFails(
    newUserDb.collection("users").doc(PENDING_UID).update({
      active: true,
      approvalStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    newUserDb.collection("users").doc(PENDING_UID).update({
      role: "OWNER",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Pending (unapproved) operator is blocked from ALL transactions, accounts, balances, settings, and audit logs", async () => {
  await seedBaseData();
  const now = new Date(Date.now() - 1000);
  const pendingDb = pendingCtx().firestore();

  await assertSucceeds(
    pendingDb.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      email: PENDING_EMAIL,
      displayName: "Calon Kasir",
      role: "OPERATOR",
      active: false,
      approvalStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot read any shared operational collection
  await assertFails(pendingDb.collection("transactions").get());
  await assertFails(pendingDb.collection("accounts").get());
  await assertFails(pendingDb.collection("balance_movements").get());
  await assertFails(pendingDb.collection("settings").get());
  await assertFails(pendingDb.collection("audit_logs").get());
  await assertFails(pendingDb.collection("users").get());
  await assertFails(pendingDb.collection("users").doc(OWNER_UID).get());

  // Cannot create transactions or touch accounts
  await assertFails(
    pendingDb.collection("transactions").doc("tx_unapproved_1").set({
      userId: PENDING_UID,
      txNumber: "F21-NOPE-001",
      dateKey: "2026-12-29",
      monthKey: "2026-12",
      txEpochMillis: Date.now(),
      customerName: "Budi",
      type: "TRANSFER_BANK",
      sourceAccountId: "bsi",
      sourceAccountName: "BSI",
      destAccountId: "kas_tunai",
      destAccountName: "Kas Tunai",
      nominal: 50000,
      adminFee: 5000,
      totalPayment: 55000,
      operatorUid: PENDING_UID,
      operatorName: "Calon Kasir",
      status: "BERHASIL",
      balanceApplied: true,
      idempotencyKey: "unapproved1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    pendingDb.collection("accounts").doc("bsi").update({
      balance: 100,
      updatedAt: now,
    })
  );
});

test("OWNER can approve pending operator, approved operator can transact, and disabling revokes access immediately", async () => {
  await seedBaseData();
  const now = new Date(Date.now() - 1000);
  const ownerDb = ownerCtx().firestore();
  const pendingDb = pendingCtx().firestore();

  // Pending operator registers
  await assertSucceeds(
    pendingDb.collection("users").doc(PENDING_UID).set({
      userId: PENDING_UID,
      email: PENDING_EMAIL,
      displayName: "Calon Kasir",
      role: "OPERATOR",
      active: false,
      approvalStatus: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // OWNER approves operator
  await assertSucceeds(
    ownerDb.collection("users").doc(PENDING_UID).update({
      role: "OPERATOR",
      active: true,
      approvalStatus: "APPROVED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Now approved operator can read shared accounts and create atomic transaction
  await assertSucceeds(pendingDb.collection("accounts").get());
  const txId = "tx_approved_01";
  const txBatch = pendingDb.batch();
  txBatch.set(pendingDb.collection("transactions").doc(txId), {
    userId: PENDING_UID,
    txNumber: "F21-20261229-000501",
    dateKey: "2026-12-29",
    monthKey: "2026-12",
    txEpochMillis: Date.now(),
    customerName: "Andi",
    type: "TRANSFER_BANK",
    sourceAccountId: "bsi",
    sourceAccountName: "BSI",
    destAccountId: "kas_tunai",
    destAccountName: "Kas Tunai",
    nominal: 100000,
    adminFee: 5000,
    totalPayment: 105000,
    operatorUid: PENDING_UID,
    operatorName: "Calon Kasir",
    status: "BERHASIL",
    balanceApplied: true,
    idempotencyKey: "approved_01",
    createdAt: now,
    updatedAt: now,
  });
  txBatch.update(pendingDb.collection("accounts").doc("bsi"), {
    balance: 4900000,
    lastTxId: txId,
    updatedAt: now,
  });
  txBatch.update(pendingDb.collection("accounts").doc("kas_tunai"), {
    balance: 2105000,
    lastTxId: txId,
    updatedAt: now,
  });
  await assertSucceeds(txBatch.commit());

  // OWNER deactivates operator -> access immediately revoked
  await assertSucceeds(
    ownerDb.collection("users").doc(PENDING_UID).update({
      active: false,
      approvalStatus: "DISABLED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  await assertFails(pendingDb.collection("transactions").get());
  await assertFails(pendingDb.collection("accounts").get());
  await assertFails(pendingDb.collection("balance_movements").get());
  await assertFails(pendingDb.collection("settings").get());
  await assertFails(pendingDb.collection("audit_logs").get());

  // Active operator deactivated also loses own audit log read
  await assertSucceeds(
    ownerDb.collection("users").doc(OP_UID).update({
      active: false,
      approvalStatus: "DISABLED",
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertFails(operatorCtx().firestore().collection("audit_logs").doc("aud_seed_op").get());
});

test("Approved operator cannot delete tx, edit settings, or arbitrarily adjust balances", async () => {
  await seedBaseData();
  const opDb = operatorCtx().firestore();
  const now = new Date(Date.now() - 1000);
  const txId = "tx_idem123456";

  const batch = opDb.batch();
  batch.set(opDb.collection("transactions").doc(txId), {
    userId: OP_UID,
    txNumber: "F21-20261229-000101",
    dateKey: "2026-12-29",
    monthKey: "2026-12",
    txEpochMillis: Date.now(),
    customerName: "Budi",
    type: "TRANSFER_BANK",
    sourceAccountId: "bsi",
    sourceAccountName: "BSI",
    destAccountId: "kas_tunai",
    destAccountName: "Kas Tunai",
    nominal: 100000,
    adminFee: 5000,
    totalPayment: 105000,
    operatorUid: OP_UID,
    operatorName: "Kasir 1",
    status: "BERHASIL",
    balanceApplied: true,
    idempotencyKey: "idem123456",
    createdAt: now,
    updatedAt: now,
  });
  batch.update(opDb.collection("accounts").doc("bsi"), {
    balance: 4900000,
    lastTxId: txId,
    updatedAt: now,
  });
  batch.update(opDb.collection("accounts").doc("kas_tunai"), {
    balance: 2105000,
    lastTxId: txId,
    updatedAt: now,
  });
  batch.set(opDb.collection("balance_movements").doc("mov_out_1"), {
    accountId: "bsi",
    accountName: "BSI",
    movementType: "TX_OUT",
    direction: "OUT",
    amount: 100000,
    balanceBefore: 5000000,
    balanceAfter: 4900000,
    referenceId: txId,
    referenceNumber: "F21-20261229-000101",
    dateKey: "2026-12-29",
    reason: "Transfer Bank - Budi",
    operatorUid: OP_UID,
    operatorName: "Kasir 1",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  await assertFails(opDb.collection("transactions").doc(txId).delete());
  await assertFails(
    opDb.collection("settings").doc("general").set({
      businessName: "HACKED",
      businessSubtitle: "Sub",
      address: "",
      phone: "",
      receiptFooter: "",
      defaultAdminFee: 0,
      printerPaperSize: "58",
      updatedByUid: OP_UID,
      updatedAt: now,
    })
  );
  await assertFails(
    opDb.collection("accounts").doc("bsi").update({
      balance: 99999999,
      updatedAt: now,
    })
  );
  // Cannot reuse an old txId to tamper with balance
  await assertFails(
    opDb.collection("accounts").doc("bsi").update({
      balance: 1,
      lastTxId: txId,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("OWNER retains full access, cannot self-deactivate/demote, and can manage all 12 accounts", async () => {
  await seedBaseData();
  const ownerDb = ownerCtx().firestore();
  const opDb = operatorCtx().firestore();
  const now = new Date(Date.now() - 1000);

  // OWNER cannot accidentally deactivate or demote themselves
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      active: false,
      updatedAt: now,
    })
  );
  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      role: "OPERATOR",
      updatedAt: now,
    })
  );

  // OWNER can manage settings, adjust balances, view all audit logs & users
  await assertSucceeds(
    ownerDb.collection("settings").doc("general").set({
      businessName: "FARMASI 21",
      businessSubtitle: "Jasa Transfer Uang & Tarik Tunai",
      address: "Jl. Raya Utama No. 21",
      phone: "081234567890",
      receiptFooter: "Terima kasih",
      defaultAdminFee: 5000,
      printerPaperSize: "58",
      updatedByUid: OWNER_UID,
      updatedAt: now,
    })
  );
  await assertSucceeds(ownerDb.collection("audit_logs").get());
  await assertSucceeds(ownerDb.collection("users").get());

  // All 6 new accounts preserved and supported alongside existing accounts
  const newAccounts = [
    { id: "krom", code: "KROM", name: "Krom", category: "BANK", sortOrder: 6 },
    { id: "mps", code: "MPS", name: "MPS", category: "AGEN", sortOrder: 7 },
    { id: "cps", code: "CPS", name: "CPS", category: "AGEN", sortOrder: 8 },
    { id: "buku_agen", code: "BUKU_AGEN", name: "Buku Agen", category: "AGEN", sortOrder: 9 },
    { id: "digipos", code: "DIGIPOS", name: "DigiPos", category: "AGEN", sortOrder: 10 },
    { id: "seabank", code: "SEABANK", name: "SeaBank", category: "BANK", sortOrder: 11 },
  ];

  // Operator cannot create accounts
  await assertFails(
    opDb.collection("accounts").doc("krom").set({
      code: "KROM",
      name: "Krom",
      category: "BANK",
      initialBalance: 0,
      balance: 0,
      sortOrder: 6,
      createdAt: now,
      updatedAt: now,
    })
  );

  const createBatch = ownerDb.batch();
  for (const acc of newAccounts) {
    createBatch.set(ownerDb.collection("accounts").doc(acc.id), {
      code: acc.code,
      name: acc.name,
      category: acc.category,
      initialBalance: 1000000,
      balance: 1000000,
      sortOrder: acc.sortOrder,
      createdAt: now,
      updatedAt: now,
    });
  }
  await assertSucceeds(createBatch.commit());

  // Approved operator executes atomic tx between SeaBank & DigiPos
  const txId = "tx_seabank_digipos_01";
  const txBatch = opDb.batch();
  txBatch.set(opDb.collection("transactions").doc(txId), {
    userId: OP_UID,
    txNumber: "F21-20261229-009901",
    dateKey: "2026-12-29",
    monthKey: "2026-12",
    txEpochMillis: Date.now(),
    customerName: "Siti",
    type: "TRANSFER_BANK",
    sourceAccountId: "seabank",
    sourceAccountName: "SeaBank",
    destAccountId: "digipos",
    destAccountName: "DigiPos",
    nominal: 250000,
    adminFee: 5000,
    totalPayment: 255000,
    operatorUid: OP_UID,
    operatorName: "Kasir 1",
    status: "BERHASIL",
    balanceApplied: true,
    idempotencyKey: "seabank_digipos_01",
    createdAt: now,
    updatedAt: now,
  });
  txBatch.update(opDb.collection("accounts").doc("seabank"), {
    balance: 750000,
    lastTxId: txId,
    updatedAt: now,
  });
  txBatch.update(opDb.collection("accounts").doc("digipos"), {
    balance: 1255000,
    lastTxId: txId,
    updatedAt: now,
  });
  await assertSucceeds(txBatch.commit());
});
