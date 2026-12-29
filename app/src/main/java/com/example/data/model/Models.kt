package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val label: String) {
    OWNER("OWNER"),
    OPERATOR("OPERATOR");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OPERATOR
    }
}

enum class AccountCode(
    val docId: String,
    val displayName: String,
    val category: String,
    val sortOrder: Int
) {
    KAS_TUNAI("kas_tunai", "Kas Tunai", "CASH", 0),
    BSI("bsi", "BSI", "BANK", 1),
    DANA("dana", "DANA", "EWALLET", 2),
    GOPAY("gopay", "GoPay", "EWALLET", 3),
    OVO("ovo", "OVO", "EWALLET", 4),
    SHOPEEPAY("shopeepay", "ShopeePay", "EWALLET", 5),
    KROM("krom", "Krom", "BANK", 6),
    MPS("mps", "MPS", "AGEN", 7),
    CPS("cps", "CPS", "AGEN", 8),
    BUKU_AGEN("buku_agen", "Buku Agen", "AGEN", 9),
    DIGIPOS("digipos", "DigiPos", "AGEN", 10),
    SEABANK("seabank", "SeaBank", "BANK", 11);

    companion object {
        fun fromRaw(raw: String?): AccountCode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: KAS_TUNAI
    }
}

enum class TransactionType(
    val label: String,
    val shortLabel: String,
    val defaultSourceId: String,
    val defaultDestId: String,
    val sourceLabel: String,
    val destLabel: String,
    val description: String
) {
    TRANSFER_BANK(
        label = "Transfer Bank",
        shortLabel = "Bank",
        defaultSourceId = "bsi",
        defaultDestId = "kas_tunai",
        sourceLabel = "Rekening Pengirim (Saldo Keluar)",
        destLabel = "Penerima Pembayaran (Saldo Masuk)",
        description = "Pelanggan bayar tunai/transfer, agen kirim ke bank tujuan."
    ),
    TRANSFER_EWALLET(
        label = "Transfer E-Wallet",
        shortLabel = "E-Wallet",
        defaultSourceId = "dana",
        defaultDestId = "kas_tunai",
        sourceLabel = "Saldo E-Wallet/Bank (Keluar)",
        destLabel = "Penerima Pembayaran (Masuk)",
        description = "Top-up atau kirim saldo DANA, GoPay, OVO, atau ShopeePay."
    ),
    TARIK_TUNAI(
        label = "Tarik Tunai",
        shortLabel = "Tarik Tunai",
        defaultSourceId = "kas_tunai",
        defaultDestId = "bsi",
        sourceLabel = "Kas Uang Keluar (Diberikan ke Pelanggan)",
        destLabel = "Rekening Masuk (Transfer dari Pelanggan)",
        description = "Pelanggan transfer ke agen, agen menyerahkan uang tunai."
    ),
    SETOR_TUNAI(
        label = "Setor Tunai",
        shortLabel = "Setor Tunai",
        defaultSourceId = "bsi",
        defaultDestId = "kas_tunai",
        sourceLabel = "Rekening Agen (Saldo Keluar)",
        destLabel = "Kas Tunai Masuk",
        description = "Pelanggan menyetor uang tunai ke rekening tujuan."
    ),
    PEMBAYARAN_LAINNYA(
        label = "Pembayaran Lainnya",
        shortLabel = "Lainnya",
        defaultSourceId = "bsi",
        defaultDestId = "kas_tunai",
        sourceLabel = "Rekening Sumber Pembayaran (Keluar)",
        destLabel = "Penerima Pembayaran (Masuk)",
        description = "Pembayaran listrik, BPJS, pulsa, tagihan, atau jasa lainnya."
    );

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TRANSFER_BANK
    }
}

enum class TransactionStatus(val label: String) {
    BERHASIL("Berhasil"),
    PENDING("Pending"),
    DIBATALKAN("Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): TransactionStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class MovementType(val label: String) {
    TX_IN("Transaksi Masuk"),
    TX_OUT("Transaksi Keluar"),
    TX_REVERSAL_IN("Pembalikan Masuk"),
    TX_REVERSAL_OUT("Pembalikan Keluar"),
    TOPUP("Penambahan Saldo"),
    WITHDRAWAL("Pengurangan Saldo"),
    TRANSFER_IN("Pindah Saldo Masuk"),
    TRANSFER_OUT("Pindah Saldo Keluar"),
    CORRECTION("Koreksi Saldo");

    companion object {
        fun fromRaw(raw: String?): MovementType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CORRECTION
    }
}

enum class ApprovalStatus(val label: String) {
    PENDING("Menunggu Persetujuan"),
    APPROVED("Disetujui"),
    DISABLED("Dinonaktifkan");

    companion object {
        fun fromRaw(raw: String?, fallbackActive: Boolean): ApprovalStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: if (fallbackActive) APPROVED else DISABLED
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val phone: String? = null,
    val role: String = UserRole.OPERATOR.name,
    val active: Boolean = false,
    val approvalStatus: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun roleEnum(): UserRole = UserRole.fromRaw(role)
    fun approvalStatusEnum(): ApprovalStatus = ApprovalStatus.fromRaw(approvalStatus, active)
}

@Keep
@IgnoreExtraProperties
data class Account(
    @DocumentId val id: String = "",
    val code: String = AccountCode.KAS_TUNAI.name,
    val name: String = "",
    val category: String = "CASH",
    val accountNumber: String? = null,
    val holderName: String? = null,
    val initialBalance: Long = 0L,
    val balance: Long = 0L,
    val lastTxId: String? = null,
    val sortOrder: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun codeEnum(): AccountCode = AccountCode.fromRaw(code)
}

@Keep
@IgnoreExtraProperties
data class CashTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val txNumber: String = "",
    val dateKey: String = "",
    val monthKey: String = "",
    val txEpochMillis: Long = 0L,
    val customerName: String = "",
    val customerPhone: String? = null,
    val type: String = TransactionType.TRANSFER_BANK.name,
    val sourceAccountId: String = "",
    val sourceAccountName: String = "",
    val destAccountId: String = "",
    val destAccountName: String = "",
    val nominal: Long = 0L,
    val adminFee: Long = 0L,
    val totalPayment: Long = 0L,
    val operatorUid: String = "",
    val operatorName: String = "",
    val notes: String? = null,
    val status: String = TransactionStatus.BERHASIL.name,
    val balanceApplied: Boolean = false,
    val cancelReason: String? = null,
    val idempotencyKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun typeEnum(): TransactionType = TransactionType.fromRaw(type)
    fun statusEnum(): TransactionStatus = TransactionStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class BalanceMovement(
    @DocumentId val id: String = "",
    val accountId: String = "",
    val accountName: String = "",
    val movementType: String = MovementType.CORRECTION.name,
    val direction: String = "IN",
    val amount: Long = 0L,
    val balanceBefore: Long = 0L,
    val balanceAfter: Long = 0L,
    val referenceId: String? = null,
    val referenceNumber: String? = null,
    val dateKey: String = "",
    val reason: String = "",
    val notes: String? = null,
    val operatorUid: String = "",
    val operatorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun movementTypeEnum(): MovementType = MovementType.fromRaw(movementType)
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    val reason: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.OPERATOR.name,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AppSettings(
    @DocumentId val id: String = "",
    val businessName: String = "FARMASI 21",
    val businessSubtitle: String = "Jasa Transfer Uang & Tarik Tunai",
    val address: String = "",
    val phone: String = "",
    val receiptFooter: String = "Terima kasih telah bertransaksi di FARMASI 21. Simpan struk ini sebagai bukti sah.",
    val defaultAdminFee: Long = 5000L,
    val printerPaperSize: String = "58",
    val printerName: String? = null,
    val printerAddress: String? = null,
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
