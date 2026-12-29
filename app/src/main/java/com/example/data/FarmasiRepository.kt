package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.Account
import com.example.data.model.AccountCode
import com.example.data.model.AppSettings
import com.example.data.model.ApprovalStatus
import com.example.data.model.AuditLog
import com.example.data.model.BalanceMovement
import com.example.data.model.CashTransaction
import com.example.data.model.MovementType
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class FarmasiRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAPPED_OWNER_EMAIL = "bang.tayim01@gmail.com"
        const val SETTINGS_DOC_ID = "general"
        private const val COL_USERS = "users"
        private const val COL_ACCOUNTS = "accounts"
        private const val COL_TRANSACTIONS = "transactions"
        private const val COL_MOVEMENTS = "balance_movements"
        private const val COL_AUDIT_LOGS = "audit_logs"
        private const val COL_SETTINGS = "settings"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus login terlebih dahulu dengan akun Google.")

    private fun isBootstrappedOwner(): Boolean {
        val u = auth.currentUser ?: return false
        return u.email.equals(BOOTSTRAPPED_OWNER_EMAIL, ignoreCase = true) && u.isEmailVerified
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)

    private fun <T> Flow<T>.logFirestoreErrors(operation: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val exceptionToLog = firestoreError ?: (error as? Exception)
            if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(exceptionToLog, operation, path)
            }
            throw error
        }

    // --- BOOTSTRAP & USER PROFILE ---

    suspend fun ensureUserProfileAndBootstrap(): Result<UserProfile> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Belum login"))
        val uid = user.uid
        val userRef = db.collection(COL_USERS).document(uid)
        return try {
            val snap = userRef.get().await()
            val profile = if (!snap.exists()) {
                val ownerAccount = isBootstrappedOwner()
                val role = if (ownerAccount) UserRole.OWNER.name else UserRole.OPERATOR.name
                val active = ownerAccount
                val approvalStatus = if (ownerAccount) ApprovalStatus.APPROVED.name else ApprovalStatus.PENDING.name
                val name = user.displayName?.takeIf { it.isNotBlank() }
                    ?: user.email?.substringBefore("@")
                    ?: "Operator"
                val payload = mapOf(
                    "userId" to uid,
                    "email" to (user.email ?: "user@farmasi21.local"),
                    "displayName" to name.take(120),
                    "photoUrl" to user.photoUrl?.toString(),
                    "role" to role,
                    "active" to active,
                    "approvalStatus" to approvalStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(payload).await()
                UserProfile(
                    id = uid,
                    userId = uid,
                    email = user.email ?: "user@farmasi21.local",
                    displayName = name.take(120),
                    photoUrl = user.photoUrl?.toString(),
                    role = role,
                    active = active,
                    approvalStatus = approvalStatus
                )
            } else {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, email = user.email ?: "", displayName = user.displayName ?: "Operator")
            }

            // Initialize 6 shared accounts & default settings once if Owner
            if (profile.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) {
                ensureDefaultAccountsAndSettings(uid)
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultAccountsAndSettings(ownerUid: String): Result<Unit> {
        return try {
            val accountsSnap = db.collection(COL_ACCOUNTS).get().await()
            val existingIds = accountsSnap.documents.map { it.id }.toSet()
            val batch = db.batch()
            var hasWrites = false

            AccountCode.entries.forEach { code ->
                if (!existingIds.contains(code.docId)) {
                    val ref = db.collection(COL_ACCOUNTS).document(code.docId)
                    batch.set(
                        ref,
                        mapOf(
                            "code" to code.name,
                            "name" to code.displayName,
                            "category" to code.category,
                            "initialBalance" to 0L,
                            "balance" to 0L,
                            "sortOrder" to code.sortOrder.toLong(),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    hasWrites = true
                }
            }

            val settingsRef = db.collection(COL_SETTINGS).document(SETTINGS_DOC_ID)
            val settingsSnap = settingsRef.get().await()
            if (!settingsSnap.exists()) {
                batch.set(
                    settingsRef,
                    mapOf(
                        "businessName" to "FARMASI 21",
                        "businessSubtitle" to "Jasa Transfer Uang & Tarik Tunai",
                        "address" to "",
                        "phone" to "",
                        "receiptFooter" to "Terima kasih telah bertransaksi di FARMASI 21. Simpan struk ini sebagai bukti sah.",
                        "defaultAdminFee" to 5000L,
                        "printerPaperSize" to "58",
                        "updatedByUid" to ownerUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                hasWrites = true
            }

            if (hasWrites) batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COL_ACCOUNTS)
            Result.failure(e)
        }
    }

    // --- REALTIME OBSERVATION FLOWS ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection(COL_USERS).document(uid)
            .snapshots()
            .map { snap -> snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .logFirestoreErrors(OperationType.GET, "$COL_USERS/$uid", uid)

    fun observeUsers(currentUid: String, isOwner: Boolean): Flow<List<UserProfile>> {
        val query: Query = if (isOwner) {
            db.collection(COL_USERS)
        } else {
            db.collection(COL_USERS).whereEqualTo("userId", currentUid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy(
                            {
                                when {
                                    it.roleEnum() == UserRole.OWNER && it.active -> 0
                                    it.approvalStatusEnum() == ApprovalStatus.PENDING -> 1
                                    it.active -> 2
                                    else -> 3
                                }
                            },
                            { it.displayName.lowercase() }
                        )
                    )
            }
            .logFirestoreErrors(OperationType.LIST, COL_USERS, currentUid)
    }

    fun observeAccounts(currentUid: String): Flow<List<Account>> =
        db.collection(COL_ACCOUNTS)
            .snapshots()
            .map { snap ->
                snap.toObjects(Account::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.sortOrder }
            }
            .logFirestoreErrors(OperationType.LIST, COL_ACCOUNTS, currentUid)

    fun observeTransactions(currentUid: String): Flow<List<CashTransaction>> =
        db.collection(COL_TRANSACTIONS)
            .snapshots()
            .map { snap ->
                snap.toObjects(CashTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.txEpochMillis }
            }
            .logFirestoreErrors(OperationType.LIST, COL_TRANSACTIONS, currentUid)

    fun observeBalanceMovements(currentUid: String): Flow<List<BalanceMovement>> =
        db.collection(COL_MOVEMENTS)
            .snapshots()
            .map { snap ->
                snap.toObjects(BalanceMovement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { FormatUtils.timestampToMillis(it.createdAt, 0L) }
            }
            .logFirestoreErrors(OperationType.LIST, COL_MOVEMENTS, currentUid)

    fun observeAuditLogs(currentUid: String, isOwner: Boolean): Flow<List<AuditLog>> {
        val query: Query = if (isOwner) {
            db.collection(COL_AUDIT_LOGS)
        } else {
            db.collection(COL_AUDIT_LOGS).whereEqualTo("actorUid", currentUid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { FormatUtils.timestampToMillis(it.createdAt, 0L) }
            }
            .logFirestoreErrors(OperationType.LIST, COL_AUDIT_LOGS, currentUid)
    }

    fun observeSettings(currentUid: String): Flow<AppSettings> =
        db.collection(COL_SETTINGS).document(SETTINGS_DOC_ID)
            .snapshots()
            .map { snap ->
                snap.toObject(AppSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AppSettings(id = SETTINGS_DOC_ID)
            }
            .logFirestoreErrors(OperationType.GET, "$COL_SETTINGS/$SETTINGS_DOC_ID", currentUid)

    // --- TRANSACTIONS (ATOMIC WITH BALANCE + MOVEMENTS + AUDIT) ---

    suspend fun saveTransaction(
        idempotencyKey: String,
        txNumber: String,
        customerName: String,
        customerPhone: String?,
        type: TransactionType,
        sourceAccountId: String,
        destAccountId: String,
        nominal: Long,
        adminFee: Long,
        notes: String?,
        status: TransactionStatus,
        operatorProfile: UserProfile,
        epochMillis: Long = System.currentTimeMillis()
    ): Result<CashTransaction> {
        val txId = sanitizeId("tx_$idempotencyKey")
        return try {
            val uid = requireUserId()
            require(operatorProfile.active || isBootstrappedOwner()) { "Akun Anda belum disetujui atau sedang dinonaktifkan oleh OWNER." }
            require(customerName.trim().isNotEmpty()) { "Nama pelanggan wajib diisi." }
            require(nominal > 0L) { "Nominal transaksi harus lebih dari Rp 0." }
            require(adminFee >= 0L) { "Biaya administrasi tidak boleh negatif." }
            require(sourceAccountId != destAccountId) { "Rekening sumber dan rekening tujuan tidak boleh sama." }

            val dateKey = FormatUtils.todayDateKeyWib(epochMillis)
            val monthKey = FormatUtils.monthKeyWib(epochMillis)
            val totalPayment = nominal + adminFee
            val shouldApply = status == TransactionStatus.BERHASIL
            val trimmedCustomer = customerName.trim().take(120)
            val trimmedPhone = customerPhone?.trim()?.takeIf { it.isNotEmpty() }?.take(30)
            val trimmedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            val txRef = db.collection(COL_TRANSACTIONS).document(txId)
            val srcRef = db.collection(COL_ACCOUNTS).document(sourceAccountId)
            val dstRef = db.collection(COL_ACCOUNTS).document(destAccountId)
            val auditRef = db.collection(COL_AUDIT_LOGS).document(sanitizeId("aud_${txId}_create"))

            val savedTx = db.runTransaction { tr ->
                val existingTx = tr.get(txRef)
                if (existingTx.exists()) {
                    // Duplicate submission prevented! Return existing tx.
                    return@runTransaction existingTx.toObject(
                        CashTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: throw IllegalStateException("Transaksi duplikat terdeteksi.")
                }

                val srcSnap = tr.get(srcRef)
                val dstSnap = tr.get(dstRef)
                if (!srcSnap.exists()) throw IllegalStateException("Rekening sumber tidak ditemukan. Pastikan owner telah menginisialisasi rekening.")
                if (!dstSnap.exists()) throw IllegalStateException("Rekening tujuan tidak ditemukan. Pastikan owner telah menginisialisasi rekening.")

                val srcName = srcSnap.getString("name") ?: sourceAccountId
                val dstName = dstSnap.getString("name") ?: destAccountId
                val srcBalance = srcSnap.getLong("balance") ?: 0L
                val dstBalance = dstSnap.getLong("balance") ?: 0L

                val srcNew = srcBalance - nominal
                val dstNew = dstBalance + totalPayment

                if (shouldApply && srcNew < 0L) {
                    throw IllegalStateException(
                        "Saldo $srcName tidak mencukupi (${FormatUtils.formatRupiah(srcBalance)}) untuk nominal ${FormatUtils.formatRupiah(nominal)}."
                    )
                }

                val txPayload = mapOf(
                    "userId" to uid,
                    "txNumber" to txNumber.take(40),
                    "dateKey" to dateKey,
                    "monthKey" to monthKey,
                    "txEpochMillis" to epochMillis,
                    "customerName" to trimmedCustomer,
                    "customerPhone" to trimmedPhone,
                    "type" to type.name,
                    "sourceAccountId" to sourceAccountId,
                    "sourceAccountName" to srcName,
                    "destAccountId" to destAccountId,
                    "destAccountName" to dstName,
                    "nominal" to nominal,
                    "adminFee" to adminFee,
                    "totalPayment" to totalPayment,
                    "operatorUid" to uid,
                    "operatorName" to operatorProfile.displayName.take(120),
                    "notes" to trimmedNotes,
                    "status" to status.name,
                    "balanceApplied" to shouldApply,
                    "idempotencyKey" to idempotencyKey.take(128),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                tr.set(txRef, txPayload)

                if (shouldApply) {
                    tr.update(
                        srcRef,
                        mapOf(
                            "balance" to srcNew,
                            "lastTxId" to txId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tr.update(
                        dstRef,
                        mapOf(
                            "balance" to dstNew,
                            "lastTxId" to txId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )

                    val movOutRef = db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${txId}_out"))
                    val movInRef = db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${txId}_in"))

                    tr.set(
                        movOutRef,
                        mapOf(
                            "accountId" to sourceAccountId,
                            "accountName" to srcName,
                            "movementType" to MovementType.TX_OUT.name,
                            "direction" to "OUT",
                            "amount" to nominal,
                            "balanceBefore" to srcBalance,
                            "balanceAfter" to srcNew,
                            "referenceId" to txId,
                            "referenceNumber" to txNumber,
                            "dateKey" to dateKey,
                            "reason" to "${type.label} - $trimmedCustomer",
                            "notes" to trimmedNotes,
                            "operatorUid" to uid,
                            "operatorName" to operatorProfile.displayName.take(120),
                            "createdAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                    )

                    tr.set(
                        movInRef,
                        mapOf(
                            "accountId" to destAccountId,
                            "accountName" to dstName,
                            "movementType" to MovementType.TX_IN.name,
                            "direction" to "IN",
                            "amount" to totalPayment,
                            "balanceBefore" to dstBalance,
                            "balanceAfter" to dstNew,
                            "referenceId" to txId,
                            "referenceNumber" to txNumber,
                            "dateKey" to dateKey,
                            "reason" to "${type.label} (+Admin) - $trimmedCustomer",
                            "notes" to trimmedNotes,
                            "operatorUid" to uid,
                            "operatorName" to operatorProfile.displayName.take(120),
                            "createdAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                    )
                }

                tr.set(
                    auditRef,
                    mapOf(
                        "action" to "CREATE_TRANSACTION",
                        "entityType" to "TRANSACTION",
                        "entityId" to txId,
                        "summary" to "Mencatat ${type.label} $txNumber an. $trimmedCustomer (${FormatUtils.formatRupiah(nominal)}, admin ${FormatUtils.formatRupiah(adminFee)}, status ${status.label})",
                        "reason" to "Transaksi baru",
                        "actorUid" to uid,
                        "actorName" to operatorProfile.displayName.take(120),
                        "actorRole" to operatorProfile.roleEnum().name,
                        "dateKey" to dateKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                CashTransaction(
                    id = txId,
                    userId = uid,
                    txNumber = txNumber,
                    dateKey = dateKey,
                    monthKey = monthKey,
                    txEpochMillis = epochMillis,
                    customerName = trimmedCustomer,
                    customerPhone = trimmedPhone,
                    type = type.name,
                    sourceAccountId = sourceAccountId,
                    sourceAccountName = srcName,
                    destAccountId = destAccountId,
                    destAccountName = dstName,
                    nominal = nominal,
                    adminFee = adminFee,
                    totalPayment = totalPayment,
                    operatorUid = uid,
                    operatorName = operatorProfile.displayName,
                    notes = trimmedNotes,
                    status = status.name,
                    balanceApplied = shouldApply,
                    idempotencyKey = idempotencyKey
                )
            }.await()

            Result.success(savedTx)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$COL_TRANSACTIONS/$txId")
            Result.failure(e)
        }
    }

    suspend fun updateTransactionStatus(
        tx: CashTransaction,
        newStatus: TransactionStatus,
        reason: String,
        actor: UserProfile
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.active || isBootstrappedOwner()) { "Akun Anda belum disetujui atau sedang dinonaktifkan oleh OWNER." }
            require(tx.id.isNotBlank()) { "ID transaksi tidak valid." }
            val trimmedReason = reason.trim().ifEmpty { "Perubahan status menjadi ${newStatus.label}" }.take(300)
            val dateKey = FormatUtils.todayDateKeyWib()
            val txRef = db.collection(COL_TRANSACTIONS).document(tx.id)
            val srcRef = db.collection(COL_ACCOUNTS).document(tx.sourceAccountId)
            val dstRef = db.collection(COL_ACCOUNTS).document(tx.destAccountId)
            val auditRef = db.collection(COL_AUDIT_LOGS).document(sanitizeId("aud_${tx.id}_${System.currentTimeMillis()}"))

            db.runTransaction { tr ->
                val curSnap = tr.get(txRef)
                if (!curSnap.exists()) throw IllegalStateException("Transaksi tidak ditemukan.")
                val wasApplied = curSnap.getBoolean("balanceApplied") ?: false
                val nominal = curSnap.getLong("nominal") ?: 0L
                val totalPayment = curSnap.getLong("totalPayment") ?: 0L
                val srcSnap = tr.get(srcRef)
                val dstSnap = tr.get(dstRef)
                val srcBalance = srcSnap.getLong("balance") ?: 0L
                val dstBalance = dstSnap.getLong("balance") ?: 0L
                val srcName = srcSnap.getString("name") ?: tx.sourceAccountName
                val dstName = dstSnap.getString("name") ?: tx.destAccountName

                var nowApplied = wasApplied

                // Case 1: Becoming BERHASIL from non-applied -> Apply balances
                if (newStatus == TransactionStatus.BERHASIL && !wasApplied) {
                    val srcNew = srcBalance - nominal
                    val dstNew = dstBalance + totalPayment
                    if (srcNew < 0L) {
                        throw IllegalStateException("Saldo $srcName tidak mencukupi (${FormatUtils.formatRupiah(srcBalance)}).")
                    }
                    tr.update(srcRef, mapOf("balance" to srcNew, "lastTxId" to tx.id, "updatedAt" to FieldValue.serverTimestamp()))
                    tr.update(dstRef, mapOf("balance" to dstNew, "lastTxId" to tx.id, "updatedAt" to FieldValue.serverTimestamp()))
                    val stamp = System.currentTimeMillis()
                    tr.set(
                        db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${tx.id}_apply_out_$stamp")),
                        mapOf(
                            "accountId" to tx.sourceAccountId, "accountName" to srcName,
                            "movementType" to MovementType.TX_OUT.name, "direction" to "OUT",
                            "amount" to nominal, "balanceBefore" to srcBalance, "balanceAfter" to srcNew,
                            "referenceId" to tx.id, "referenceNumber" to tx.txNumber, "dateKey" to dateKey,
                            "reason" to "Transaksi dikonfirmasi Berhasil", "operatorUid" to uid,
                            "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tr.set(
                        db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${tx.id}_apply_in_$stamp")),
                        mapOf(
                            "accountId" to tx.destAccountId, "accountName" to dstName,
                            "movementType" to MovementType.TX_IN.name, "direction" to "IN",
                            "amount" to totalPayment, "balanceBefore" to dstBalance, "balanceAfter" to dstNew,
                            "referenceId" to tx.id, "referenceNumber" to tx.txNumber, "dateKey" to dateKey,
                            "reason" to "Transaksi dikonfirmasi Berhasil (+Admin)", "operatorUid" to uid,
                            "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nowApplied = true
                }
                // Case 2: Cancelled/Pending from applied -> Reverse balances
                else if (newStatus != TransactionStatus.BERHASIL && wasApplied) {
                    val srcNew = srcBalance + nominal
                    val dstNew = dstBalance - totalPayment
                    if (dstNew < 0L) {
                        throw IllegalStateException("Saldo $dstName saat ini (${FormatUtils.formatRupiah(dstBalance)}) tidak cukup untuk pembalikan ${FormatUtils.formatRupiah(totalPayment)}.")
                    }
                    tr.update(srcRef, mapOf("balance" to srcNew, "lastTxId" to tx.id, "updatedAt" to FieldValue.serverTimestamp()))
                    tr.update(dstRef, mapOf("balance" to dstNew, "lastTxId" to tx.id, "updatedAt" to FieldValue.serverTimestamp()))
                    val stamp = System.currentTimeMillis()
                    tr.set(
                        db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${tx.id}_rev_in_$stamp")),
                        mapOf(
                            "accountId" to tx.sourceAccountId, "accountName" to srcName,
                            "movementType" to MovementType.TX_REVERSAL_IN.name, "direction" to "IN",
                            "amount" to nominal, "balanceBefore" to srcBalance, "balanceAfter" to srcNew,
                            "referenceId" to tx.id, "referenceNumber" to tx.txNumber, "dateKey" to dateKey,
                            "reason" to "Pembalikan: $trimmedReason", "operatorUid" to uid,
                            "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tr.set(
                        db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${tx.id}_rev_out_$stamp")),
                        mapOf(
                            "accountId" to tx.destAccountId, "accountName" to dstName,
                            "movementType" to MovementType.TX_REVERSAL_OUT.name, "direction" to "OUT",
                            "amount" to totalPayment, "balanceBefore" to dstBalance, "balanceAfter" to dstNew,
                            "referenceId" to tx.id, "referenceNumber" to tx.txNumber, "dateKey" to dateKey,
                            "reason" to "Pembalikan: $trimmedReason", "operatorUid" to uid,
                            "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nowApplied = false
                }

                val updates = mutableMapOf<String, Any>(
                    "status" to newStatus.name,
                    "balanceApplied" to nowApplied,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (newStatus == TransactionStatus.DIBATALKAN) {
                    updates["cancelReason"] = trimmedReason
                }
                tr.update(txRef, updates)

                tr.set(
                    auditRef,
                    mapOf(
                        "action" to if (newStatus == TransactionStatus.DIBATALKAN) "CANCEL_TRANSACTION" else "UPDATE_TX_STATUS",
                        "entityType" to "TRANSACTION",
                        "entityId" to tx.id,
                        "summary" to "Mengubah status ${tx.txNumber} dari ${tx.statusEnum().label} ke ${newStatus.label}",
                        "reason" to trimmedReason,
                        "actorUid" to uid,
                        "actorName" to actor.displayName.take(120),
                        "actorRole" to actor.roleEnum().name,
                        "dateKey" to dateKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_TRANSACTIONS/${tx.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteTransactionPermanently(
        tx: CashTransaction,
        reason: String,
        actor: UserProfile
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) {
                "Hanya OWNER yang dapat menghapus transaksi secara permanen."
            }
            require(reason.trim().length >= 3) { "Alasan penghapusan minimal 3 karakter." }
            val trimmedReason = reason.trim().take(300)
            val dateKey = FormatUtils.todayDateKeyWib()
            val txRef = db.collection(COL_TRANSACTIONS).document(tx.id)
            val srcRef = db.collection(COL_ACCOUNTS).document(tx.sourceAccountId)
            val dstRef = db.collection(COL_ACCOUNTS).document(tx.destAccountId)
            val auditRef = db.collection(COL_AUDIT_LOGS).document(sanitizeId("aud_${tx.id}_del_${System.currentTimeMillis()}"))

            db.runTransaction { tr ->
                val curSnap = tr.get(txRef)
                if (!curSnap.exists()) throw IllegalStateException("Transaksi sudah dihapus.")
                val wasApplied = curSnap.getBoolean("balanceApplied") ?: false
                val nominal = curSnap.getLong("nominal") ?: 0L
                val totalPayment = curSnap.getLong("totalPayment") ?: 0L

                if (wasApplied) {
                    val srcSnap = tr.get(srcRef)
                    val dstSnap = tr.get(dstRef)
                    val srcBalance = srcSnap.getLong("balance") ?: 0L
                    val dstBalance = dstSnap.getLong("balance") ?: 0L
                    val srcNew = srcBalance + nominal
                    val dstNew = dstBalance - totalPayment
                    if (dstNew < 0L) {
                        throw IllegalStateException("Saldo ${dstSnap.getString("name")} tidak cukup untuk membalik transaksi sebelum dihapus.")
                    }
                    tr.update(srcRef, mapOf("balance" to srcNew, "updatedAt" to FieldValue.serverTimestamp()))
                    tr.update(dstRef, mapOf("balance" to dstNew, "updatedAt" to FieldValue.serverTimestamp()))
                    val stamp = System.currentTimeMillis()
                    tr.set(
                        db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${tx.id}_del_in_$stamp")),
                        mapOf(
                            "accountId" to tx.sourceAccountId, "accountName" to (srcSnap.getString("name") ?: tx.sourceAccountName),
                            "movementType" to MovementType.TX_REVERSAL_IN.name, "direction" to "IN",
                            "amount" to nominal, "balanceBefore" to srcBalance, "balanceAfter" to srcNew,
                            "referenceId" to tx.id, "referenceNumber" to tx.txNumber, "dateKey" to dateKey,
                            "reason" to "Hapus transaksi: $trimmedReason", "operatorUid" to uid,
                            "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                    tr.set(
                        db.collection(COL_MOVEMENTS).document(sanitizeId("mov_${tx.id}_del_out_$stamp")),
                        mapOf(
                            "accountId" to tx.destAccountId, "accountName" to (dstSnap.getString("name") ?: tx.destAccountName),
                            "movementType" to MovementType.TX_REVERSAL_OUT.name, "direction" to "OUT",
                            "amount" to totalPayment, "balanceBefore" to dstBalance, "balanceAfter" to dstNew,
                            "referenceId" to tx.id, "referenceNumber" to tx.txNumber, "dateKey" to dateKey,
                            "reason" to "Hapus transaksi: $trimmedReason", "operatorUid" to uid,
                            "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }

                tr.delete(txRef)
                tr.set(
                    auditRef,
                    mapOf(
                        "action" to "DELETE_TRANSACTION",
                        "entityType" to "TRANSACTION",
                        "entityId" to tx.id,
                        "summary" to "Menghapus permanen ${tx.txNumber} an. ${tx.customerName} (${FormatUtils.formatRupiah(tx.nominal)})",
                        "reason" to trimmedReason,
                        "actorUid" to uid,
                        "actorName" to actor.displayName.take(120),
                        "actorRole" to actor.roleEnum().name,
                        "dateKey" to dateKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COL_TRANSACTIONS/${tx.id}")
            Result.failure(e)
        }
    }

    // --- BALANCE MANAGEMENT (OWNER) ---

    suspend fun adjustBalance(
        accountId: String,
        movementType: MovementType,
        amount: Long,
        targetNewBalance: Long? = null,
        reason: String,
        notes: String?,
        actor: UserProfile
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) {
                "Hanya OWNER yang dapat mengubah saldo rekening."
            }
            require(reason.trim().length >= 3) { "Alasan wajib diisi minimal 3 karakter." }
            val trimmedReason = reason.trim().take(300)
            val trimmedNotes = notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
            val dateKey = FormatUtils.todayDateKeyWib()
            val accRef = db.collection(COL_ACCOUNTS).document(accountId)
            val stamp = UUID.randomUUID().toString().replace("-", "").take(12)
            val movRef = db.collection(COL_MOVEMENTS).document("mov_adj_$stamp")
            val audRef = db.collection(COL_AUDIT_LOGS).document("aud_adj_$stamp")

            db.runTransaction { tr ->
                val accSnap = tr.get(accRef)
                if (!accSnap.exists()) throw IllegalStateException("Rekening tidak ditemukan.")
                val accName = accSnap.getString("name") ?: accountId
                val before = accSnap.getLong("balance") ?: 0L

                val after: Long
                val direction: String
                val deltaAbs: Long

                when (movementType) {
                    MovementType.TOPUP -> {
                        require(amount > 0L) { "Nominal penambahan harus lebih dari 0." }
                        after = before + amount
                        direction = "IN"
                        deltaAbs = amount
                    }
                    MovementType.WITHDRAWAL -> {
                        require(amount > 0L) { "Nominal pengurangan harus lebih dari 0." }
                        if (before - amount < 0L) {
                            throw IllegalStateException("Saldo $accName tidak mencukupi (${FormatUtils.formatRupiah(before)}).")
                        }
                        after = before - amount
                        direction = "OUT"
                        deltaAbs = amount
                    }
                    MovementType.CORRECTION -> {
                        val target = targetNewBalance ?: throw IllegalStateException("Saldo koreksi wajib diisi.")
                        require(target >= 0L) { "Saldo tidak boleh negatif." }
                        val diff = target - before
                        if (diff == 0L) throw IllegalStateException("Saldo koreksi sama dengan saldo saat ini.")
                        after = target
                        direction = if (diff > 0) "IN" else "OUT"
                        deltaAbs = kotlin.math.abs(diff)
                    }
                    else -> throw IllegalStateException("Tipe penyesuaian saldo tidak didukung.")
                }

                tr.update(accRef, mapOf("balance" to after, "updatedAt" to FieldValue.serverTimestamp()))
                tr.set(
                    movRef,
                    mapOf(
                        "accountId" to accountId,
                        "accountName" to accName,
                        "movementType" to movementType.name,
                        "direction" to direction,
                        "amount" to deltaAbs,
                        "balanceBefore" to before,
                        "balanceAfter" to after,
                        "dateKey" to dateKey,
                        "reason" to trimmedReason,
                        "notes" to trimmedNotes,
                        "operatorUid" to uid,
                        "operatorName" to actor.displayName.take(120),
                        "createdAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }
                )
                tr.set(
                    audRef,
                    mapOf(
                        "action" to movementType.name,
                        "entityType" to "ACCOUNT",
                        "entityId" to accountId,
                        "summary" to "${movementType.label} $accName: ${FormatUtils.formatRupiah(before)} -> ${FormatUtils.formatRupiah(after)}",
                        "reason" to trimmedReason,
                        "actorUid" to uid,
                        "actorName" to actor.displayName.take(120),
                        "actorRole" to actor.roleEnum().name,
                        "dateKey" to dateKey,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_ACCOUNTS/$accountId")
            Result.failure(e)
        }
    }

    suspend fun transferBetweenAccounts(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        adminFee: Long,
        reason: String,
        actor: UserProfile
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) {
                "Hanya OWNER yang dapat memindahkan saldo antar rekening."
            }
            require(fromAccountId != toAccountId) { "Rekening asal dan tujuan harus berbeda." }
            require(amount > 0L) { "Nominal pemindahan harus lebih dari 0." }
            require(adminFee >= 0L) { "Biaya transfer tidak boleh negatif." }
            val trimmedReason = reason.trim().ifEmpty { "Pemindahan saldo antar rekening" }.take(300)
            val dateKey = FormatUtils.todayDateKeyWib()
            val stamp = UUID.randomUUID().toString().replace("-", "").take(12)
            val fromRef = db.collection(COL_ACCOUNTS).document(fromAccountId)
            val toRef = db.collection(COL_ACCOUNTS).document(toAccountId)

            db.runTransaction { tr ->
                val fromSnap = tr.get(fromRef)
                val toSnap = tr.get(toRef)
                if (!fromSnap.exists() || !toSnap.exists()) throw IllegalStateException("Rekening tidak ditemukan.")

                val fromName = fromSnap.getString("name") ?: fromAccountId
                val toName = toSnap.getString("name") ?: toAccountId
                val fromBefore = fromSnap.getLong("balance") ?: 0L
                val toBefore = toSnap.getLong("balance") ?: 0L
                val totalDebit = amount + adminFee

                if (fromBefore < totalDebit) {
                    throw IllegalStateException("Saldo $fromName tidak cukup (${FormatUtils.formatRupiah(fromBefore)}).")
                }

                val fromAfter = fromBefore - totalDebit
                val toAfter = toBefore + amount

                tr.update(fromRef, mapOf("balance" to fromAfter, "updatedAt" to FieldValue.serverTimestamp()))
                tr.update(toRef, mapOf("balance" to toAfter, "updatedAt" to FieldValue.serverTimestamp()))

                tr.set(
                    db.collection(COL_MOVEMENTS).document("mov_tr_out_$stamp"),
                    mapOf(
                        "accountId" to fromAccountId, "accountName" to fromName,
                        "movementType" to MovementType.TRANSFER_OUT.name, "direction" to "OUT",
                        "amount" to totalDebit, "balanceBefore" to fromBefore, "balanceAfter" to fromAfter,
                        "referenceNumber" to "TRF-$stamp", "dateKey" to dateKey,
                        "reason" to "Pindah saldo ke $toName${if (adminFee > 0) " (biaya ${FormatUtils.formatRupiah(adminFee)})" else ""}",
                        "notes" to trimmedReason, "operatorUid" to uid,
                        "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tr.set(
                    db.collection(COL_MOVEMENTS).document("mov_tr_in_$stamp"),
                    mapOf(
                        "accountId" to toAccountId, "accountName" to toName,
                        "movementType" to MovementType.TRANSFER_IN.name, "direction" to "IN",
                        "amount" to amount, "balanceBefore" to toBefore, "balanceAfter" to toAfter,
                        "referenceNumber" to "TRF-$stamp", "dateKey" to dateKey,
                        "reason" to "Pindah saldo dari $fromName",
                        "notes" to trimmedReason, "operatorUid" to uid,
                        "operatorName" to actor.displayName.take(120), "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                tr.set(
                    db.collection(COL_AUDIT_LOGS).document("aud_tr_$stamp"),
                    mapOf(
                        "action" to "TRANSFER_ACCOUNT", "entityType" to "ACCOUNT",
                        "entityId" to fromAccountId,
                        "summary" to "Memindahkan ${FormatUtils.formatRupiah(amount)} dari $fromName ke $toName",
                        "reason" to trimmedReason, "actorUid" to uid,
                        "actorName" to actor.displayName.take(120), "actorRole" to actor.roleEnum().name,
                        "dateKey" to dateKey, "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COL_ACCOUNTS)
            Result.failure(e)
        }
    }

    suspend fun updateAccountInfo(
        accountId: String,
        accountNumber: String,
        holderName: String,
        actor: UserProfile
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) { "Hanya OWNER yang dapat mengubah data rekening." }
            val ref = db.collection(COL_ACCOUNTS).document(accountId)
            val updates = mapOf(
                "accountNumber" to accountNumber.trim().take(60),
                "holderName" to holderName.trim().take(100),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.update(updates).await()
            db.collection(COL_AUDIT_LOGS).document("aud_acc_${System.currentTimeMillis()}").set(
                mapOf(
                    "action" to "UPDATE_ACCOUNT", "entityType" to "ACCOUNT", "entityId" to accountId,
                    "summary" to "Memperbarui detail rekening $accountId",
                    "reason" to "Pengelolaan rekening",
                    "actorUid" to uid, "actorName" to actor.displayName.take(120),
                    "actorRole" to actor.roleEnum().name, "dateKey" to FormatUtils.todayDateKeyWib(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_ACCOUNTS/$accountId")
            Result.failure(e)
        }
    }

    // --- USER MANAGEMENT ---

    suspend fun updateUserAccess(
        targetUser: UserProfile,
        newRole: UserRole,
        newActive: Boolean,
        actor: UserProfile
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) { "Hanya OWNER yang dapat mengelola pengguna." }
            require(targetUser.userId != uid || (newActive && newRole == actor.roleEnum())) {
                "Tidak dapat menonaktifkan atau menurunkan peran akun sendiri."
            }
            val newApprovalStatus = if (newActive) ApprovalStatus.APPROVED.name else ApprovalStatus.DISABLED.name
            val actionLabel = when {
                targetUser.approvalStatusEnum() == ApprovalStatus.PENDING && newActive -> "menyetujui & mengaktifkan"
                targetUser.approvalStatusEnum() == ApprovalStatus.PENDING && !newActive -> "menolak"
                newActive -> "mengaktifkan"
                else -> "menonaktifkan"
            }
            db.collection(COL_USERS).document(targetUser.userId).update(
                mapOf(
                    "role" to newRole.name,
                    "active" to newActive,
                    "approvalStatus" to newApprovalStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection(COL_AUDIT_LOGS).document("aud_usr_${System.currentTimeMillis()}").set(
                mapOf(
                    "action" to "UPDATE_USER_ACCESS", "entityType" to "USER", "entityId" to targetUser.userId,
                    "summary" to "OWNER $actionLabel akun ${targetUser.displayName} (${newRole.name})",
                    "reason" to "Persetujuan & manajemen pengguna",
                    "actorUid" to uid, "actorName" to actor.displayName.take(120),
                    "actorRole" to actor.roleEnum().name, "dateKey" to FormatUtils.todayDateKeyWib(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_USERS/${targetUser.userId}")
            Result.failure(e)
        }
    }

    suspend fun updateOwnProfile(displayName: String, phone: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(displayName.trim().isNotEmpty()) { "Nama tidak boleh kosong." }
            db.collection(COL_USERS).document(uid).update(
                mapOf(
                    "displayName" to displayName.trim().take(120),
                    "phone" to phone.trim().take(30),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COL_USERS/${uidOrGuest()}")
            Result.failure(e)
        }
    }

    private fun uidOrGuest(): String = auth.currentUser?.uid ?: "guest"

    // --- SETTINGS ---

    suspend fun saveSettings(settings: AppSettings, actor: UserProfile): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) { "Hanya OWNER yang dapat mengubah pengaturan utama." }
            val payload = mapOf(
                "businessName" to settings.businessName.trim().ifEmpty { "FARMASI 21" }.take(80),
                "businessSubtitle" to settings.businessSubtitle.trim().ifEmpty { "Jasa Transfer Uang & Tarik Tunai" }.take(120),
                "address" to settings.address.trim().take(240),
                "phone" to settings.phone.trim().take(40),
                "receiptFooter" to settings.receiptFooter.trim().take(240),
                "defaultAdminFee" to settings.defaultAdminFee.coerceIn(0L, 1_000_000L),
                "printerPaperSize" to if (settings.printerPaperSize == "80") "80" else "58",
                "printerName" to settings.printerName?.take(100),
                "printerAddress" to settings.printerAddress?.take(60),
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.collection(COL_SETTINGS).document(SETTINGS_DOC_ID).set(payload, SetOptions.merge()).await()
            db.collection(COL_AUDIT_LOGS).document("aud_set_${System.currentTimeMillis()}").set(
                mapOf(
                    "action" to "UPDATE_SETTINGS", "entityType" to "SETTINGS", "entityId" to SETTINGS_DOC_ID,
                    "summary" to "Memperbarui pengaturan utama aplikasi",
                    "reason" to "Pengaturan usaha & printer",
                    "actorUid" to uid, "actorName" to actor.displayName.take(120),
                    "actorRole" to actor.roleEnum().name, "dateKey" to FormatUtils.todayDateKeyWib(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_SETTINGS/$SETTINGS_DOC_ID")
            Result.failure(e)
        }
    }

    // --- BACKUP & RESTORE (JSON) ---

    suspend fun exportBackupJson(): Result<String> {
        return try {
            requireUserId()
            val accountsSnap = db.collection(COL_ACCOUNTS).get().await()
            val txSnap = db.collection(COL_TRANSACTIONS).get().await()
            val movSnap = db.collection(COL_MOVEMENTS).get().await()
            val settingsSnap = db.collection(COL_SETTINGS).document(SETTINGS_DOC_ID).get().await()

            val root = JSONObject()
            root.put("app", "FARMASI 21")
            root.put("version", 1)
            root.put("exportedAtEpoch", System.currentTimeMillis())

            val accArr = JSONArray()
            accountsSnap.documents.forEach { d ->
                accArr.put(JSONObject().apply {
                    put("id", d.id)
                    put("code", d.getString("code") ?: "")
                    put("name", d.getString("name") ?: "")
                    put("category", d.getString("category") ?: "CASH")
                    put("accountNumber", d.getString("accountNumber") ?: "")
                    put("holderName", d.getString("holderName") ?: "")
                    put("initialBalance", d.getLong("initialBalance") ?: 0L)
                    put("balance", d.getLong("balance") ?: 0L)
                    put("sortOrder", d.getLong("sortOrder") ?: 0L)
                })
            }
            root.put("accounts", accArr)

            val txArr = JSONArray()
            txSnap.documents.forEach { d ->
                txArr.put(JSONObject().apply {
                    put("id", d.id)
                    put("txNumber", d.getString("txNumber") ?: "")
                    put("dateKey", d.getString("dateKey") ?: "")
                    put("monthKey", d.getString("monthKey") ?: "")
                    put("txEpochMillis", d.getLong("txEpochMillis") ?: 0L)
                    put("customerName", d.getString("customerName") ?: "")
                    put("customerPhone", d.getString("customerPhone") ?: "")
                    put("type", d.getString("type") ?: "TRANSFER_BANK")
                    put("sourceAccountId", d.getString("sourceAccountId") ?: "")
                    put("sourceAccountName", d.getString("sourceAccountName") ?: "")
                    put("destAccountId", d.getString("destAccountId") ?: "")
                    put("destAccountName", d.getString("destAccountName") ?: "")
                    put("nominal", d.getLong("nominal") ?: 0L)
                    put("adminFee", d.getLong("adminFee") ?: 0L)
                    put("totalPayment", d.getLong("totalPayment") ?: 0L)
                    put("operatorName", d.getString("operatorName") ?: "")
                    put("notes", d.getString("notes") ?: "")
                    put("status", d.getString("status") ?: "BERHASIL")
                    put("balanceApplied", d.getBoolean("balanceApplied") ?: false)
                    put("idempotencyKey", d.getString("idempotencyKey") ?: d.id)
                })
            }
            root.put("transactions", txArr)

            val movArr = JSONArray()
            movSnap.documents.forEach { d ->
                movArr.put(JSONObject().apply {
                    put("id", d.id)
                    put("accountId", d.getString("accountId") ?: "")
                    put("accountName", d.getString("accountName") ?: "")
                    put("movementType", d.getString("movementType") ?: "CORRECTION")
                    put("direction", d.getString("direction") ?: "IN")
                    put("amount", d.getLong("amount") ?: 0L)
                    put("balanceBefore", d.getLong("balanceBefore") ?: 0L)
                    put("balanceAfter", d.getLong("balanceAfter") ?: 0L)
                    put("referenceNumber", d.getString("referenceNumber") ?: "")
                    put("dateKey", d.getString("dateKey") ?: "")
                    put("reason", d.getString("reason") ?: "")
                    put("notes", d.getString("notes") ?: "")
                    put("operatorName", d.getString("operatorName") ?: "")
                })
            }
            root.put("balance_movements", movArr)

            if (settingsSnap.exists()) {
                root.put("settings", JSONObject().apply {
                    put("businessName", settingsSnap.getString("businessName") ?: "FARMASI 21")
                    put("businessSubtitle", settingsSnap.getString("businessSubtitle") ?: "Jasa Transfer Uang & Tarik Tunai")
                    put("address", settingsSnap.getString("address") ?: "")
                    put("phone", settingsSnap.getString("phone") ?: "")
                    put("receiptFooter", settingsSnap.getString("receiptFooter") ?: "")
                    put("defaultAdminFee", settingsSnap.getLong("defaultAdminFee") ?: 5000L)
                    put("printerPaperSize", settingsSnap.getString("printerPaperSize") ?: "58")
                })
            }
            Result.success(root.toString(2))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "backup")
            Result.failure(e)
        }
    }

    suspend fun restoreBackupJson(jsonText: String, actor: UserProfile): Result<String> {
        return try {
            val uid = requireUserId()
            require(actor.roleEnum() == UserRole.OWNER || isBootstrappedOwner()) {
                "Hanya OWNER yang dapat memulihkan cadangan data."
            }
            val root = JSONObject(jsonText)
            require(root.optString("app") == "FARMASI 21") {
                "File cadangan bukan format FARMASI 21 yang valid."
            }

            var restoredAccounts = 0
            var restoredTx = 0

            val accArr = root.optJSONArray("accounts") ?: JSONArray()
            val batch = db.batch()
            for (i in 0 until accArr.length()) {
                val obj = accArr.getJSONObject(i)
                val id = sanitizeId(obj.getString("id"))
                val ref = db.collection(COL_ACCOUNTS).document(id)
                batch.set(
                    ref,
                    mapOf(
                        "code" to obj.optString("code", "KAS_TUNAI"),
                        "name" to obj.optString("name", id),
                        "category" to obj.optString("category", "CASH"),
                        "accountNumber" to obj.optString("accountNumber", ""),
                        "holderName" to obj.optString("holderName", ""),
                        "initialBalance" to obj.optLong("initialBalance", 0L),
                        "balance" to obj.optLong("balance", 0L),
                        "sortOrder" to obj.optLong("sortOrder", i.toLong()),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                restoredAccounts++
            }
            batch.commit().await()

            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            // Write in chunks of 400 to respect Firestore batch limit (500)
            var idx = 0
            while (idx < txArr.length()) {
                val chunkBatch = db.batch()
                val end = minOf(idx + 400, txArr.length())
                for (i in idx until end) {
                    val obj = txArr.getJSONObject(i)
                    val id = sanitizeId(obj.getString("id"))
                    val ref = db.collection(COL_TRANSACTIONS).document(id)
                    chunkBatch.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "txNumber" to obj.optString("txNumber", "F21-RST-$i"),
                            "dateKey" to obj.optString("dateKey", FormatUtils.todayDateKeyWib()),
                            "monthKey" to obj.optString("monthKey", FormatUtils.monthKeyWib()),
                            "txEpochMillis" to obj.optLong("txEpochMillis", System.currentTimeMillis()),
                            "customerName" to obj.optString("customerName", "Pelanggan"),
                            "customerPhone" to obj.optString("customerPhone", "").takeIf { it.isNotBlank() },
                            "type" to obj.optString("type", TransactionType.TRANSFER_BANK.name),
                            "sourceAccountId" to sanitizeId(obj.optString("sourceAccountId", "bsi")),
                            "sourceAccountName" to obj.optString("sourceAccountName", "BSI"),
                            "destAccountId" to sanitizeId(obj.optString("destAccountId", "kas_tunai")),
                            "destAccountName" to obj.optString("destAccountName", "Kas Tunai"),
                            "nominal" to obj.optLong("nominal", 1L).coerceAtLeast(1L),
                            "adminFee" to obj.optLong("adminFee", 0L).coerceAtLeast(0L),
                            "totalPayment" to (obj.optLong("nominal", 1L).coerceAtLeast(1L) + obj.optLong("adminFee", 0L).coerceAtLeast(0L)),
                            "operatorUid" to uid,
                            "operatorName" to obj.optString("operatorName", actor.displayName).take(120),
                            "notes" to obj.optString("notes", "").takeIf { it.isNotBlank() },
                            "status" to obj.optString("status", TransactionStatus.BERHASIL.name),
                            "balanceApplied" to obj.optBoolean("balanceApplied", false),
                            "idempotencyKey" to obj.optString("idempotencyKey", id).take(128),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null }
                    )
                    restoredTx++
                }
                chunkBatch.commit().await()
                idx = end
            }

            db.collection(COL_AUDIT_LOGS).document("aud_restore_${System.currentTimeMillis()}").set(
                mapOf(
                    "action" to "RESTORE_BACKUP", "entityType" to "SYSTEM", "entityId" to "backup",
                    "summary" to "Memulihkan cadangan: $restoredAccounts rekening & $restoredTx transaksi",
                    "reason" to "Pemulihan data JSON",
                    "actorUid" to uid, "actorName" to actor.displayName.take(120),
                    "actorRole" to actor.roleEnum().name, "dateKey" to FormatUtils.todayDateKeyWib(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success("Berhasil memulihkan $restoredAccounts rekening dan $restoredTx transaksi.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "restore")
            Result.failure(e)
        }
    }
}
