package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FarmasiRepository
import com.example.data.FormatUtils
import com.example.data.model.Account
import com.example.data.model.AppSettings
import com.example.data.model.AuditLog
import com.example.data.model.BalanceMovement
import com.example.data.model.CashTransaction
import com.example.data.model.MovementType
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardSummary(
    val todayTxCount: Int = 0,
    val todaySuccessCount: Int = 0,
    val todayPendingCount: Int = 0,
    val todayMoneyIn: Long = 0L,
    val todayMoneyOut: Long = 0L,
    val todayAdminIncome: Long = 0L,
    val totalCashAndBank: Long = 0L,
    val last7Days: List<DailyTrendPoint> = emptyList()
)

data class DailyTrendPoint(
    val dateKey: String,
    val label: String,
    val volume: Long,
    val adminIncome: Long,
    val count: Int
)

sealed interface AppFeedback {
    data class Success(val message: String) : AppFeedback
    data class Error(val message: String) : AppFeedback
}

@OptIn(ExperimentalCoroutinesApi::class)
class FarmasiViewModel(
    private val repository: FarmasiRepository,
    val currentUserId: String
) : ViewModel() {

    private val _bootstrapState = MutableStateFlow<UiState<UserProfile>>(UiState.Loading)
    val bootstrapState: StateFlow<UiState<UserProfile>> = _bootstrapState.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableSharedFlow<AppFeedback>(extraBufferCapacity = 4)
    val feedback: SharedFlow<AppFeedback> = _feedback.asSharedFlow()

    private fun <T> Flow<T>.toSafeUiState(fallbackMsg: String): StateFlow<UiState<T>> =
        map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toSafeUiState("Gagal memuat profil pengguna.")

    val currentProfile: StateFlow<UserProfile?> =
        combine(profileState, bootstrapState) { observed, bootstrapped ->
            when (observed) {
                is UiState.Success -> observed.data ?: (bootstrapped as? UiState.Success)?.data
                else -> (bootstrapped as? UiState.Success)?.data
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val isActiveMember: StateFlow<Boolean> =
        currentProfile.map { it?.active == true }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val isOwner: StateFlow<Boolean> =
        currentProfile.map { it?.active == true && it.roleEnum() == UserRole.OWNER }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val accountsState: StateFlow<UiState<List<Account>>> =
        isActiveMember.flatMapLatest { active ->
            if (!active) flowOf(emptyList()) else repository.observeAccounts(currentUserId)
        }.toSafeUiState("Gagal memuat daftar rekening.")

    val transactionsState: StateFlow<UiState<List<CashTransaction>>> =
        isActiveMember.flatMapLatest { active ->
            if (!active) flowOf(emptyList()) else repository.observeTransactions(currentUserId)
        }.toSafeUiState("Gagal memuat riwayat transaksi.")

    val movementsState: StateFlow<UiState<List<BalanceMovement>>> =
        isActiveMember.flatMapLatest { active ->
            if (!active) flowOf(emptyList()) else repository.observeBalanceMovements(currentUserId)
        }.toSafeUiState("Gagal memuat mutasi saldo.")

    val settingsState: StateFlow<UiState<AppSettings>> =
        isActiveMember.flatMapLatest { active ->
            if (!active) flowOf(AppSettings()) else repository.observeSettings(currentUserId)
        }.toSafeUiState("Gagal memuat pengaturan.")

    val usersState: StateFlow<UiState<List<UserProfile>>> =
        combine(isActiveMember, isOwner) { active, owner -> active to owner }
            .flatMapLatest { (active, owner) ->
                if (!active) flowOf(emptyList()) else repository.observeUsers(currentUserId, owner)
            }.toSafeUiState("Gagal memuat daftar pengguna.")

    val auditLogsState: StateFlow<UiState<List<AuditLog>>> =
        combine(isActiveMember, isOwner) { active, owner -> active to owner }
            .flatMapLatest { (active, owner) ->
                if (!active) flowOf(emptyList()) else repository.observeAuditLogs(currentUserId, owner)
            }.toSafeUiState("Gagal memuat catatan audit.")

    val dashboardSummary: StateFlow<DashboardSummary> =
        combine(transactionsState, accountsState) { txUi, accUi ->
            val txs = (txUi as? UiState.Success)?.data.orEmpty()
            val accs = (accUi as? UiState.Success)?.data.orEmpty()
            val todayKey = FormatUtils.todayDateKeyWib()
            val todayAll = txs.filter { it.dateKey == todayKey }
            val todaySuccess = todayAll.filter { it.statusEnum() == TransactionStatus.BERHASIL }

            val dayKeys = FormatUtils.lastNDaysKeys(7)
            val grouped = txs.filter { it.statusEnum() == TransactionStatus.BERHASIL }.groupBy { it.dateKey }
            val trend = dayKeys.map { key ->
                val list = grouped[key].orEmpty()
                DailyTrendPoint(
                    dateKey = key,
                    label = FormatUtils.formatShortDateFromKey(key).take(6),
                    volume = list.sumOf { it.nominal },
                    adminIncome = list.sumOf { it.adminFee },
                    count = list.size
                )
            }

            DashboardSummary(
                todayTxCount = todayAll.size,
                todaySuccessCount = todaySuccess.size,
                todayPendingCount = todayAll.count { it.statusEnum() == TransactionStatus.PENDING },
                todayMoneyIn = todaySuccess.sumOf { it.totalPayment },
                todayMoneyOut = todaySuccess.sumOf { it.nominal },
                todayAdminIncome = todaySuccess.sumOf { it.adminFee },
                totalCashAndBank = accs.sumOf { it.balance },
                last7Days = trend
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DashboardSummary())

    init {
        bootstrap()
    }

    fun bootstrap() {
        viewModelScope.launch {
            _bootstrapState.value = UiState.Loading
            repository.ensureUserProfileAndBootstrap()
                .onSuccess { profile ->
                    _bootstrapState.value = UiState.Success(profile)
                }
                .onFailure { err ->
                    _bootstrapState.value = UiState.Error(err.localizedMessage ?: "Gagal menyiapkan akun.")
                }
        }
    }

    fun ensureAccountsInitialized() {
        viewModelScope.launch {
            _isBusy.value = true
            repository.ensureDefaultAccountsAndSettings(currentUserId)
                .onSuccess { _feedback.tryEmit(AppFeedback.Success("Rekening bersama berhasil disiapkan.")) }
                .onFailure { _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal menyiapkan rekening.")) }
            _isBusy.value = false
        }
    }

    fun saveTransaction(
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
        epochMillis: Long,
        onSaved: (CashTransaction) -> Unit
    ) {
        if (_isBusy.value) return
        val profile = currentProfile.value ?: run {
            _feedback.tryEmit(AppFeedback.Error("Profil operator belum siap."))
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveTransaction(
                idempotencyKey = idempotencyKey,
                txNumber = txNumber,
                customerName = customerName,
                customerPhone = customerPhone,
                type = type,
                sourceAccountId = sourceAccountId,
                destAccountId = destAccountId,
                nominal = nominal,
                adminFee = adminFee,
                notes = notes,
                status = status,
                operatorProfile = profile,
                epochMillis = epochMillis
            ).onSuccess { saved ->
                _feedback.tryEmit(AppFeedback.Success("Transaksi ${saved.txNumber} berhasil disimpan."))
                onSaved(saved)
            }.onFailure { err ->
                _feedback.tryEmit(AppFeedback.Error(err.localizedMessage ?: "Gagal menyimpan transaksi."))
            }
            _isBusy.value = false
        }
    }

    fun updateTransactionStatus(
        tx: CashTransaction,
        newStatus: TransactionStatus,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateTransactionStatus(tx, newStatus, reason, profile)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("Status transaksi diperbarui ke ${newStatus.label}."))
                    onDone()
                }
                .onFailure {
                    _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal mengubah status transaksi."))
                }
            _isBusy.value = false
        }
    }

    fun deleteTransaction(tx: CashTransaction, reason: String, onDone: () -> Unit = {}) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteTransactionPermanently(tx, reason, profile)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("Transaksi ${tx.txNumber} dihapus & dicatat di audit log."))
                    onDone()
                }
                .onFailure {
                    _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal menghapus transaksi."))
                }
            _isBusy.value = false
        }
    }

    fun adjustBalance(
        accountId: String,
        movementType: MovementType,
        amount: Long,
        targetNewBalance: Long? = null,
        reason: String,
        notes: String?,
        onDone: () -> Unit = {}
    ) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.adjustBalance(accountId, movementType, amount, targetNewBalance, reason, notes, profile)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("${movementType.label} berhasil dicatat."))
                    onDone()
                }
                .onFailure {
                    _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal memperbarui saldo."))
                }
            _isBusy.value = false
        }
    }

    fun transferBetweenAccounts(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        adminFee: Long,
        reason: String,
        onDone: () -> Unit = {}
    ) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.transferBetweenAccounts(fromAccountId, toAccountId, amount, adminFee, reason, profile)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("Pemindahan saldo berhasil dicatat."))
                    onDone()
                }
                .onFailure {
                    _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal memindahkan saldo."))
                }
            _isBusy.value = false
        }
    }

    fun updateAccountInfo(
        accountId: String,
        accountNumber: String,
        holderName: String,
        onDone: () -> Unit = {}
    ) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAccountInfo(accountId, accountNumber, holderName, profile)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("Informasi rekening berhasil disimpan."))
                    onDone()
                }
                .onFailure {
                    _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal memperbarui rekening."))
                }
            _isBusy.value = false
        }
    }

    fun updateUserAccess(target: UserProfile, role: UserRole, active: Boolean) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateUserAccess(target, role, active, profile)
                .onSuccess { _feedback.tryEmit(AppFeedback.Success("Akses ${target.displayName} diperbarui.")) }
                .onFailure { _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal memperbarui akses pengguna.")) }
            _isBusy.value = false
        }
    }

    fun updateOwnProfile(displayName: String, phone: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateOwnProfile(displayName, phone)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("Profil berhasil diperbarui."))
                    onDone()
                }
                .onFailure { _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal memperbarui profil.")) }
            _isBusy.value = false
        }
    }

    fun saveSettings(settings: AppSettings, onDone: () -> Unit = {}) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.saveSettings(settings, profile)
                .onSuccess {
                    _feedback.tryEmit(AppFeedback.Success("Pengaturan aplikasi berhasil disimpan."))
                    onDone()
                }
                .onFailure { _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal menyimpan pengaturan.")) }
            _isBusy.value = false
        }
    }

    fun exportBackupJson(onReady: (String) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.exportBackupJson()
                .onSuccess { onReady(it) }
                .onFailure { _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal membuat cadangan data.")) }
            _isBusy.value = false
        }
    }

    fun restoreBackupJson(json: String) {
        val profile = currentProfile.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.restoreBackupJson(json, profile)
                .onSuccess { msg -> _feedback.tryEmit(AppFeedback.Success(msg)) }
                .onFailure { _feedback.tryEmit(AppFeedback.Error(it.localizedMessage ?: "Gagal memulihkan data cadangan.")) }
            _isBusy.value = false
        }
    }

    fun notifyInfo(message: String) {
        _feedback.tryEmit(AppFeedback.Success(message))
    }

    fun notifyError(message: String) {
        _feedback.tryEmit(AppFeedback.Error(message))
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5000L
    }
}
