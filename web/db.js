import { initializeApp } from "https://www.gstatic.com/firebasejs/11.1.0/firebase-app.js";
import {
  getAuth,
  GoogleAuthProvider,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  onSnapshot,
  query,
  where,
  writeBatch,
  runTransaction,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.1.0/firebase-firestore.js";
import {
  FIREBASE_CONFIG,
  FIRESTORE_DATABASE_ID,
  BOOTSTRAPPED_OWNER_EMAIL,
  isFirebaseWebConfigured
} from "./firebase-config.js";
import {
  ACCOUNTS_CATALOG,
  approvalStatusOf,
  sanitizeId,
  randomId,
  todayDateKeyWib,
  monthKeyWib,
  timestampToMillis,
  TX_TYPE_LABEL
} from "./models.js";

let app = null;
let auth = null;
let db = null;

export function initFirebase() {
  if (!isFirebaseWebConfigured()) return false;
  if (!app) {
    app = initializeApp(FIREBASE_CONFIG);
    auth = getAuth(app);
    db = getFirestore(app, FIRESTORE_DATABASE_ID);
  }
  return true;
}

export function getAuthInstance() { return auth; }
export function getDbInstance() { return db; }

export function watchAuth(cb) {
  return onAuthStateChanged(auth, cb);
}

export async function handleRedirectSignIn() {
  try {
    await getRedirectResult(auth);
  } catch (e) {
    console.warn("Redirect sign-in notice:", e?.message);
  }
}

export async function signInWithGoogle() {
  const provider = new GoogleAuthProvider();
  provider.setCustomParameters({ prompt: "select_account" });
  try {
    return await signInWithPopup(auth, provider);
  } catch (err) {
    const code = err?.code || "";
    if (code === "auth/popup-blocked" || code === "auth/operation-not-supported-in-this-environment") {
      return await signInWithRedirect(auth, provider);
    }
    throw err;
  }
}

export async function logoutUser() {
  if (auth) await signOut(auth);
}

function isBootstrappedOwnerUser(user) {
  return Boolean(
    user &&
    user.email &&
    user.email.toLowerCase() === BOOTSTRAPPED_OWNER_EMAIL.toLowerCase() &&
    user.emailVerified
  );
}

export async function ensureUserProfileAndBootstrap(user) {
  const uid = user.uid;
  const userRef = doc(db, "users", uid);
  const snap = await getDoc(userRef);
  let profile;

  if (!snap.exists()) {
    const ownerAcc = isBootstrappedOwnerUser(user);
    const role = ownerAcc ? "OWNER" : "OPERATOR";
    const active = ownerAcc;
    const approvalStatus = ownerAcc ? "APPROVED" : "PENDING";
    const displayName = (user.displayName && user.displayName.trim()) ||
      (user.email ? user.email.split("@")[0] : "Operator");

    const payload = {
      userId: uid,
      email: user.email || "user@farmasi21.local",
      displayName: displayName.slice(0, 120),
      role,
      active,
      approvalStatus,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };
    if (user.photoURL) payload.photoUrl = user.photoURL;
    await setDoc(userRef, payload);
    profile = { id: uid, ...payload };
  } else {
    profile = { id: snap.id, ...snap.data() };
  }

  if (profile.role === "OWNER" || isBootstrappedOwnerUser(user)) {
    await ensureDefaultAccountsAndSettings(uid);
  }
  return profile;
}

/**
 * Non-destructive & additive: only creates missing accounts out of 12
 * and default settings if absent. Never alters existing balances or txs.
 */
export async function ensureDefaultAccountsAndSettings(ownerUid) {
  const existing = await getDocs(collection(db, "accounts"));
  const existingIds = new Set(existing.docs.map((d) => d.id));
  const batch = writeBatch(db);
  let hasWrites = false;

  for (const acc of ACCOUNTS_CATALOG) {
    if (!existingIds.has(acc.id)) {
      batch.set(doc(db, "accounts", acc.id), {
        code: acc.code,
        name: acc.name,
        category: acc.category,
        initialBalance: 0,
        balance: 0,
        sortOrder: acc.sortOrder,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      });
      hasWrites = true;
    }
  }

  const settingsRef = doc(db, "settings", "general");
  const settingsSnap = await getDoc(settingsRef);
  if (!settingsSnap.exists()) {
    batch.set(settingsRef, {
      businessName: "FARMASI 21",
      businessSubtitle: "Jasa Transfer Uang & Tarik Tunai",
      address: "",
      phone: "",
      receiptFooter: "Terima kasih telah bertransaksi di FARMASI 21. Simpan struk ini sebagai bukti sah.",
      defaultAdminFee: 5000,
      printerPaperSize: "58",
      updatedByUid: ownerUid,
      updatedAt: serverTimestamp()
    });
    hasWrites = true;
  }

  if (hasWrites) await batch.commit();
}

export function subscribeProfile(uid, onData, onError) {
  return onSnapshot(
    doc(db, "users", uid),
    (snap) => onData(snap.exists() ? { id: snap.id, ...snap.data() } : null),
    onError
  );
}

export function subscribeSharedData(uid, isOwner, handlers) {
  const unsubs = [];

  unsubs.push(onSnapshot(
    collection(db, "accounts"),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (a.sortOrder || 0) - (b.sortOrder || 0));
      handlers.onAccounts(list);
    },
    handlers.onError
  ));

  unsubs.push(onSnapshot(
    collection(db, "transactions"),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (b.txEpochMillis || 0) - (a.txEpochMillis || 0));
      handlers.onTransactions(list);
    },
    handlers.onError
  ));

  unsubs.push(onSnapshot(
    collection(db, "balance_movements"),
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt));
      handlers.onMovements(list);
    },
    handlers.onError
  ));

  unsubs.push(onSnapshot(
    doc(db, "settings", "general"),
    (snap) => handlers.onSettings(snap.exists() ? { id: snap.id, ...snap.data() } : null),
    handlers.onError
  ));

  const usersQuery = isOwner
    ? collection(db, "users")
    : query(collection(db, "users"), where("userId", "==", uid));
  unsubs.push(onSnapshot(
    usersQuery,
    (snap) => {
      const rank = (u) => {
        if (u.role === "OWNER" && u.active) return 0;
        if (approvalStatusOf(u) === "PENDING") return 1;
        if (u.active) return 2;
        return 3;
      };
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => rank(a) - rank(b) || (a.displayName || "").localeCompare(b.displayName || ""));
      handlers.onUsers(list);
    },
    handlers.onError
  ));

  const auditQuery = isOwner
    ? collection(db, "audit_logs")
    : query(collection(db, "audit_logs"), where("actorUid", "==", uid));
  unsubs.push(onSnapshot(
    auditQuery,
    (snap) => {
      const list = snap.docs.map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt));
      handlers.onAuditLogs(list);
    },
    handlers.onError
  ));

  return () => unsubs.forEach((u) => u());
}

export async function saveTransaction(input, operatorProfile) {
  const uid = auth.currentUser?.uid;
  if (!uid) throw new Error("Silakan login dengan Google terlebih dahulu.");
  if (!operatorProfile?.active) throw new Error("Akun Anda belum disetujui atau sedang dinonaktifkan OWNER.");

  const nominal = Math.round(Number(input.nominal) || 0);
  const adminFee = Math.round(Number(input.adminFee) || 0);
  if (!input.customerName?.trim()) throw new Error("Nama pelanggan wajib diisi.");
  if (nominal <= 0) throw new Error("Nominal harus lebih dari Rp 0.");
  if (adminFee < 0) throw new Error("Biaya admin tidak boleh negatif.");
  if (input.sourceAccountId === input.destAccountId) throw new Error("Rekening sumber dan tujuan tidak boleh sama.");

  const txId = sanitizeId(`tx_${input.idempotencyKey}`);
  const epochMillis = input.epochMillis || Date.now();
  const dateKey = todayDateKeyWib(epochMillis);
  const monthKey = monthKeyWib(epochMillis);
  const totalPayment = nominal + adminFee;
  const shouldApply = input.status === "BERHASIL";

  const txRef = doc(db, "transactions", txId);
  const srcRef = doc(db, "accounts", input.sourceAccountId);
  const dstRef = doc(db, "accounts", input.destAccountId);
  const auditRef = doc(db, "audit_logs", sanitizeId(`aud_${txId}_create`));

  return await runTransaction(db, async (tr) => {
    const existing = await tr.get(txRef);
    if (existing.exists()) return { id: existing.id, ...existing.data(), duplicate: true };

    const srcSnap = await tr.get(srcRef);
    const dstSnap = await tr.get(dstRef);
    if (!srcSnap.exists() || !dstSnap.exists()) throw new Error("Rekening sumber atau tujuan tidak ditemukan.");

    const srcBal = Number(srcSnap.data().balance || 0);
    const dstBal = Number(dstSnap.data().balance || 0);
    const srcName = srcSnap.data().name || input.sourceAccountId;
    const dstName = dstSnap.data().name || input.destAccountId;

    if (shouldApply && srcBal < nominal) {
      throw new Error(`Saldo ${srcName} tidak mencukupi (tersisa ${srcBal.toLocaleString("id-ID")}).`);
    }

    const txData = {
      userId: uid,
      txNumber: input.txNumber,
      dateKey,
      monthKey,
      txEpochMillis: epochMillis,
      customerName: input.customerName.trim().slice(0, 120),
      type: input.type,
      sourceAccountId: input.sourceAccountId,
      sourceAccountName: srcName,
      destAccountId: input.destAccountId,
      destAccountName: dstName,
      nominal,
      adminFee,
      totalPayment,
      operatorUid: uid,
      operatorName: (operatorProfile.displayName || "Operator").slice(0, 120),
      status: input.status,
      balanceApplied: shouldApply,
      idempotencyKey: input.idempotencyKey,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    };
    if (input.customerPhone?.trim()) txData.customerPhone = input.customerPhone.trim().slice(0, 30);
    if (input.notes?.trim()) txData.notes = input.notes.trim().slice(0, 500);

    tr.set(txRef, txData);

    if (shouldApply) {
      const srcNew = srcBal - nominal;
      const dstNew = dstBal + totalPayment;
      tr.update(srcRef, { balance: srcNew, lastTxId: txId, updatedAt: serverTimestamp() });
      tr.update(dstRef, { balance: dstNew, lastTxId: txId, updatedAt: serverTimestamp() });

      tr.set(doc(db, "balance_movements", sanitizeId(`mov_out_${txId}`)), {
        accountId: input.sourceAccountId,
        accountName: srcName,
        movementType: "TX_OUT",
        direction: "OUT",
        amount: nominal,
        balanceBefore: srcBal,
        balanceAfter: srcNew,
        referenceId: txId,
        referenceNumber: input.txNumber,
        dateKey,
        reason: `${TX_TYPE_LABEL[input.type] || input.type} - ${txData.customerName}`,
        operatorUid: uid,
        operatorName: txData.operatorName,
        createdAt: serverTimestamp()
      });

      tr.set(doc(db, "balance_movements", sanitizeId(`mov_in_${txId}`)), {
        accountId: input.destAccountId,
        accountName: dstName,
        movementType: "TX_IN",
        direction: "IN",
        amount: totalPayment,
        balanceBefore: dstBal,
        balanceAfter: dstNew,
        referenceId: txId,
        referenceNumber: input.txNumber,
        dateKey,
        reason: `${TX_TYPE_LABEL[input.type] || input.type} - ${txData.customerName}`,
        operatorUid: uid,
        operatorName: txData.operatorName,
        createdAt: serverTimestamp()
      });
    }

    tr.set(auditRef, {
      action: "CREATE_TRANSACTION",
      entityType: "TRANSACTION",
      entityId: txId,
      summary: `${txData.txNumber} (${TX_TYPE_LABEL[input.type] || input.type}) a.n. ${txData.customerName} Rp ${nominal.toLocaleString("id-ID")} [${txData.status}]`,
      reason: "Pencatatan transaksi kasir web",
      actorUid: uid,
      actorName: txData.operatorName,
      actorRole: operatorProfile.role || "OPERATOR",
      dateKey,
      createdAt: serverTimestamp()
    });

    return { id: txId, ...txData };
  });
}

export async function updateTransactionStatus(tx, newStatus, reason, actor) {
  const uid = auth.currentUser?.uid;
  if (!uid) throw new Error("Silakan login terlebih dahulu.");
  if (!actor?.active) throw new Error("Akun Anda tidak aktif.");

  const dateKey = todayDateKeyWib();
  const txRef = doc(db, "transactions", tx.id);
  const srcRef = doc(db, "accounts", tx.sourceAccountId);
  const dstRef = doc(db, "accounts", tx.destAccountId);
  const cleanReason = (reason || `Perubahan status menjadi ${newStatus}`).trim().slice(0, 300);

  await runTransaction(db, async (tr) => {
    const cur = await tr.get(txRef);
    if (!cur.exists()) throw new Error("Transaksi tidak ditemukan.");
    const data = cur.data();
    const wasApplied = Boolean(data.balanceApplied);
    const srcSnap = await tr.get(srcRef);
    const dstSnap = await tr.get(dstRef);
    const srcBal = Number(srcSnap.data().balance || 0);
    const dstBal = Number(dstSnap.data().balance || 0);
    const srcName = srcSnap.data().name || tx.sourceAccountName;
    const dstName = dstSnap.data().name || tx.destAccountName;
    const nominal = Number(data.nominal || 0);
    const totalPayment = Number(data.totalPayment || 0);

    let nowApplied = wasApplied;

    if (newStatus === "BERHASIL" && !wasApplied) {
      if (srcBal < nominal) throw new Error(`Saldo ${srcName} tidak mencukupi.`);
      const srcNew = srcBal - nominal;
      const dstNew = dstBal + totalPayment;
      tr.update(srcRef, { balance: srcNew, lastTxId: tx.id, updatedAt: serverTimestamp() });
      tr.update(dstRef, { balance: dstNew, lastTxId: tx.id, updatedAt: serverTimestamp() });
      tr.set(doc(db, "balance_movements", randomId("mov_out")), {
        accountId: tx.sourceAccountId, accountName: srcName, movementType: "TX_OUT", direction: "OUT",
        amount: nominal, balanceBefore: srcBal, balanceAfter: srcNew, referenceId: tx.id,
        referenceNumber: data.txNumber, dateKey, reason: cleanReason,
        operatorUid: uid, operatorName: (actor.displayName || "Operator").slice(0, 120), createdAt: serverTimestamp()
      });
      tr.set(doc(db, "balance_movements", randomId("mov_in")), {
        accountId: tx.destAccountId, accountName: dstName, movementType: "TX_IN", direction: "IN",
        amount: totalPayment, balanceBefore: dstBal, balanceAfter: dstNew, referenceId: tx.id,
        referenceNumber: data.txNumber, dateKey, reason: cleanReason,
        operatorUid: uid, operatorName: (actor.displayName || "Operator").slice(0, 120), createdAt: serverTimestamp()
      });
      nowApplied = true;
    } else if (newStatus === "DIBATALKAN" && wasApplied) {
      if (actor.role !== "OWNER") throw new Error("Hanya OWNER yang dapat membatalkan transaksi yang sudah berhasil.");
      if (dstBal < totalPayment) throw new Error(`Saldo ${dstName} tidak cukup untuk pembalikan pembatalan.`);
      const srcNew = srcBal + nominal;
      const dstNew = dstBal - totalPayment;
      tr.update(srcRef, { balance: srcNew, updatedAt: serverTimestamp() });
      tr.update(dstRef, { balance: dstNew, updatedAt: serverTimestamp() });
      tr.set(doc(db, "balance_movements", randomId("mov_revin")), {
        accountId: tx.sourceAccountId, accountName: srcName, movementType: "TX_REVERSAL_IN", direction: "IN",
        amount: nominal, balanceBefore: srcBal, balanceAfter: srcNew, referenceId: tx.id,
        referenceNumber: data.txNumber, dateKey, reason: `Batal: ${cleanReason}`,
        operatorUid: uid, operatorName: (actor.displayName || "Owner").slice(0, 120), createdAt: serverTimestamp()
      });
      tr.set(doc(db, "balance_movements", randomId("mov_revout")), {
        accountId: tx.destAccountId, accountName: dstName, movementType: "TX_REVERSAL_OUT", direction: "OUT",
        amount: totalPayment, balanceBefore: dstBal, balanceAfter: dstNew, referenceId: tx.id,
        referenceNumber: data.txNumber, dateKey, reason: `Batal: ${cleanReason}`,
        operatorUid: uid, operatorName: (actor.displayName || "Owner").slice(0, 120), createdAt: serverTimestamp()
      });
      nowApplied = false;
    }

    const patch = { status: newStatus, balanceApplied: nowApplied, updatedAt: serverTimestamp() };
    if (newStatus === "DIBATALKAN") patch.cancelReason = cleanReason;
    tr.update(txRef, patch);

    tr.set(doc(db, "audit_logs", randomId("aud_tx")), {
      action: newStatus === "DIBATALKAN" ? "CANCEL_TRANSACTION" : "UPDATE_TRANSACTION_STATUS",
      entityType: "TRANSACTION", entityId: tx.id,
      summary: `${data.txNumber} diubah ke ${newStatus}`,
      reason: cleanReason, actorUid: uid,
      actorName: (actor.displayName || "User").slice(0, 120),
      actorRole: actor.role || "OPERATOR", dateKey, createdAt: serverTimestamp()
    });
  });
}

export async function deleteTransactionPermanently(tx, reason, actor) {
  const uid = auth.currentUser?.uid;
  if (actor?.role !== "OWNER") throw new Error("Hanya OWNER yang dapat menghapus transaksi secara permanen.");
  const cleanReason = (reason || "Penghapusan transaksi oleh OWNER").trim().slice(0, 300);
  const dateKey = todayDateKeyWib();

  await runTransaction(db, async (tr) => {
    const txRef = doc(db, "transactions", tx.id);
    const cur = await tr.get(txRef);
    if (!cur.exists()) return;
    const data = cur.data();

    if (data.balanceApplied) {
      const srcRef = doc(db, "accounts", data.sourceAccountId);
      const dstRef = doc(db, "accounts", data.destAccountId);
      const srcSnap = await tr.get(srcRef);
      const dstSnap = await tr.get(dstRef);
      const srcBal = Number(srcSnap.data().balance || 0);
      const dstBal = Number(dstSnap.data().balance || 0);
      const nominal = Number(data.nominal || 0);
      const totalPayment = Number(data.totalPayment || 0);
      if (dstBal < totalPayment) throw new Error(`Saldo ${data.destAccountName} tidak cukup untuk membalik transaksi.`);
      tr.update(srcRef, { balance: srcBal + nominal, updatedAt: serverTimestamp() });
      tr.update(dstRef, { balance: dstBal - totalPayment, updatedAt: serverTimestamp() });
    }

    tr.delete(txRef);
    tr.set(doc(db, "audit_logs", randomId("aud_del")), {
      action: "DELETE_TRANSACTION", entityType: "TRANSACTION", entityId: tx.id,
      summary: `Hapus permanen ${data.txNumber} (${data.customerName})`,
      reason: cleanReason, actorUid: uid,
      actorName: (actor.displayName || "Owner").slice(0, 120),
      actorRole: "OWNER", dateKey, createdAt: serverTimestamp()
    });
  });
}

export async function adjustAccountBalance(accountId, movementType, amount, reason, notes, actor) {
  const uid = auth.currentUser?.uid;
  if (actor?.role !== "OWNER") throw new Error("Hanya OWNER yang dapat mengubah saldo rekening.");
  const amt = Math.round(Number(amount) || 0);
  if (amt <= 0) throw new Error("Nominal harus lebih dari Rp 0.");
  const cleanReason = (reason || "").trim().slice(0, 300);
  if (!cleanReason) throw new Error("Alasan wajib diisi.");
  const dateKey = todayDateKeyWib();

  await runTransaction(db, async (tr) => {
    const accRef = doc(db, "accounts", accountId);
    const snap = await tr.get(accRef);
    if (!snap.exists()) throw new Error("Rekening tidak ditemukan.");
    const before = Number(snap.data().balance || 0);
    const name = snap.data().name || accountId;
    const isAdd = movementType === "TOPUP";
    const after = isAdd ? before + amt : before - amt;
    if (after < 0) throw new Error(`Saldo ${name} tidak mencukupi untuk pengurangan.`);

    tr.update(accRef, { balance: after, updatedAt: serverTimestamp() });
    const mov = {
      accountId, accountName: name, movementType, direction: isAdd ? "IN" : "OUT",
      amount: amt, balanceBefore: before, balanceAfter: after, dateKey,
      reason: cleanReason, operatorUid: uid,
      operatorName: (actor.displayName || "Owner").slice(0, 120), createdAt: serverTimestamp()
    };
    if (notes?.trim()) mov.notes = notes.trim().slice(0, 500);
    tr.set(doc(db, "balance_movements", randomId("mov_adj")), mov);
    tr.set(doc(db, "audit_logs", randomId("aud_adj")), {
      action: "ADJUST_BALANCE", entityType: "ACCOUNT", entityId: accountId,
      summary: `${isAdd ? "Tambah" : "Kurang"} saldo ${name} Rp ${amt.toLocaleString("id-ID")}`,
      reason: cleanReason, actorUid: uid,
      actorName: (actor.displayName || "Owner").slice(0, 120),
      actorRole: "OWNER", dateKey, createdAt: serverTimestamp()
    });
  });
}

export async function transferBetweenAccounts(fromId, toId, amount, reason, actor) {
  const uid = auth.currentUser?.uid;
  if (actor?.role !== "OWNER") throw new Error("Hanya OWNER yang dapat memindahkan saldo.");
  const amt = Math.round(Number(amount) || 0);
  if (amt <= 0) throw new Error("Nominal harus lebih dari Rp 0.");
  if (fromId === toId) throw new Error("Rekening asal dan tujuan harus berbeda.");
  const cleanReason = (reason || "Pemindahan saldo antar rekening").trim().slice(0, 300);
  const dateKey = todayDateKeyWib();

  await runTransaction(db, async (tr) => {
    const fRef = doc(db, "accounts", fromId);
    const tRef = doc(db, "accounts", toId);
    const fSnap = await tr.get(fRef);
    const tSnap = await tr.get(tRef);
    if (!fSnap.exists() || !tSnap.exists()) throw new Error("Rekening tidak ditemukan.");
    const fBal = Number(fSnap.data().balance || 0);
    const tBal = Number(tSnap.data().balance || 0);
    if (fBal < amt) throw new Error(`Saldo ${fSnap.data().name} tidak mencukupi.`);
    const fNew = fBal - amt;
    const tNew = tBal + amt;
    tr.update(fRef, { balance: fNew, updatedAt: serverTimestamp() });
    tr.update(tRef, { balance: tNew, updatedAt: serverTimestamp() });
    tr.set(doc(db, "balance_movements", randomId("mov_trout")), {
      accountId: fromId, accountName: fSnap.data().name, movementType: "TRANSFER_OUT", direction: "OUT",
      amount: amt, balanceBefore: fBal, balanceAfter: fNew, dateKey, reason: cleanReason,
      operatorUid: uid, operatorName: (actor.displayName || "Owner").slice(0, 120), createdAt: serverTimestamp()
    });
    tr.set(doc(db, "balance_movements", randomId("mov_trin")), {
      accountId: toId, accountName: tSnap.data().name, movementType: "TRANSFER_IN", direction: "IN",
      amount: amt, balanceBefore: tBal, balanceAfter: tNew, dateKey, reason: cleanReason,
      operatorUid: uid, operatorName: (actor.displayName || "Owner").slice(0, 120), createdAt: serverTimestamp()
    });
    tr.set(doc(db, "audit_logs", randomId("aud_tr")), {
      action: "TRANSFER_BALANCE", entityType: "ACCOUNT", entityId: fromId,
      summary: `Pindah saldo ${fSnap.data().name} -> ${tSnap.data().name} Rp ${amt.toLocaleString("id-ID")}`,
      reason: cleanReason, actorUid: uid,
      actorName: (actor.displayName || "Owner").slice(0, 120),
      actorRole: "OWNER", dateKey, createdAt: serverTimestamp()
    });
  });
}

export async function updateUserAccess(target, newRole, newActive, actor) {
  const uid = auth.currentUser?.uid;
  if (actor?.role !== "OWNER") throw new Error("Hanya OWNER yang dapat mengelola pengguna.");
  if (target.userId === uid && (!newActive || newRole !== actor.role)) {
    throw new Error("Tidak dapat menonaktifkan atau menurunkan peran akun sendiri.");
  }
  const newApprovalStatus = newActive ? "APPROVED" : "DISABLED";
  await updateDoc(doc(db, "users", target.userId), {
    role: newRole,
    active: newActive,
    approvalStatus: newApprovalStatus,
    updatedAt: serverTimestamp()
  });
  await setDoc(doc(db, "audit_logs", randomId("aud_usr")), {
    action: "UPDATE_USER_ACCESS", entityType: "USER", entityId: target.userId,
    summary: `OWNER ${newActive ? "menyetujui/mengaktifkan" : "menonaktifkan"} ${target.displayName} (${newRole})`,
    reason: "Persetujuan & manajemen pengguna",
    actorUid: uid, actorName: (actor.displayName || "Owner").slice(0, 120),
    actorRole: "OWNER", dateKey: todayDateKeyWib(), createdAt: serverTimestamp()
  });
}

export async function updateSettings(patch, actor) {
  const uid = auth.currentUser?.uid;
  if (actor?.role !== "OWNER") throw new Error("Hanya OWNER yang dapat mengubah pengaturan.");
  await setDoc(doc(db, "settings", "general"), {
    businessName: (patch.businessName || "FARMASI 21").trim().slice(0, 80),
    businessSubtitle: (patch.businessSubtitle || "Jasa Transfer Uang & Tarik Tunai").trim().slice(0, 120),
    address: (patch.address || "").trim().slice(0, 240),
    phone: (patch.phone || "").trim().slice(0, 40),
    receiptFooter: (patch.receiptFooter || "").trim().slice(0, 240),
    defaultAdminFee: Math.max(0, Math.round(Number(patch.defaultAdminFee) || 0)),
    printerPaperSize: patch.printerPaperSize === "80" ? "80" : "58",
    updatedByUid: uid,
    updatedAt: serverTimestamp()
  });
  await setDoc(doc(db, "audit_logs", randomId("aud_set")), {
    action: "UPDATE_SETTINGS", entityType: "SETTINGS", entityId: "general",
    summary: "Pengaturan aplikasi diperbarui",
    reason: "Pengaturan usaha",
    actorUid: uid, actorName: (actor.displayName || "Owner").slice(0, 120),
    actorRole: "OWNER", dateKey: todayDateKeyWib(), createdAt: serverTimestamp()
  });
}
