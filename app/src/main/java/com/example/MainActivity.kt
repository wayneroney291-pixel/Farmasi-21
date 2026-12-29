package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FarmasiRepository
import com.example.data.model.AppSettings
import com.example.data.model.CashTransaction
import com.example.data.model.UiState
import com.example.ui.AppFeedback
import com.example.ui.FarmasiViewModel
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingBox
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BalanceManagementScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.MenuHubScreen
import com.example.ui.screens.NewTransactionScreen
import com.example.ui.screens.PendingOrDisabledAccessScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReceiptAndDetailDialog
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UsersAndAuditScreen
import com.example.ui.screens.signOutUser
import com.example.ui.theme.Blue100
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Farmasi21Theme
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate500
import com.example.ui.theme.SurfaceApp
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private enum class AppDestination(val label: String, val icon: ImageVector? = null, val isBottomTab: Boolean = false) {
    DASHBOARD("Beranda", Icons.Rounded.Home, true),
    HISTORY("Riwayat", Icons.Rounded.ReceiptLong, true),
    NEW_TX("Catat", Icons.Rounded.AddCircle, true),
    BALANCE("Saldo", Icons.Rounded.AccountBalanceWallet, true),
    MENU("Menu", Icons.Rounded.GridView, true),
    REPORTS("Laporan"),
    ACCOUNTS("Rekening"),
    USERS("Pengguna"),
    AUDIT("Audit Log"),
    SETTINGS("Pengaturan"),
    PROFILE("Profil")
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#0B1F44")),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.WHITE, android.graphics.Color.WHITE)
        )
        setContent {
            Farmasi21Theme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            MainAppShell(currentUserId = user.uid)
        }
    }
}

@Composable
private fun MainAppShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: FarmasiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FarmasiViewModel(FarmasiRepository(db), currentUserId)
            }
        }
    )

    val bootstrapState by viewModel.bootstrapState.collectAsStateWithLifecycle()
    val profile by viewModel.currentProfile.collectAsStateWithLifecycle()
    val isOwner by viewModel.isOwner.collectAsStateWithLifecycle()
    val accountsState by viewModel.accountsState.collectAsStateWithLifecycle()
    val txState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val movState by viewModel.movementsState.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val usersState by viewModel.usersState.collectAsStateWithLifecycle()
    val auditState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val summary by viewModel.dashboardSummary.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var currentDest by remember { mutableStateOf(AppDestination.DASHBOARD) }
    var selectedTx by remember { mutableStateOf<CashTransaction?>(null) }
    var balanceAccountFilter by remember { mutableStateOf<String?>(null) }
    var lastErrorSnack by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.feedback.collect { fb ->
            when (fb) {
                is AppFeedback.Success -> {
                    lastErrorSnack = false
                    snackbarHostState.showSnackbar(fb.message)
                }
                is AppFeedback.Error -> {
                    lastErrorSnack = true
                    snackbarHostState.showSnackbar(fb.message)
                }
            }
        }
    }

    if (currentDest != AppDestination.DASHBOARD && currentDest.isBottomTab) {
        BackHandler { currentDest = AppDestination.DASHBOARD }
    }

    val accounts = (accountsState as? UiState.Success)?.data.orEmpty()
    val transactions = (txState as? UiState.Success)?.data.orEmpty()
    val movements = (movState as? UiState.Success)?.data.orEmpty()
    val settings = (settingsState as? UiState.Success)?.data ?: AppSettings()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val auditLogs = (auditState as? UiState.Success)?.data.orEmpty()

    val isApprovedMember = (bootstrapState is UiState.Success) && (profile?.active == true)
    val bottomTabs = remember { AppDestination.entries.filter { it.isBottomTab } }
    val showMainNav = isApprovedMember && currentDest.isBottomTab

    val doSignOut: () -> Unit = {
        signOutUser(credentialManager, scope)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = SurfaceApp,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (lastErrorSnack) Crimson700 else Emerald700,
                        contentColor = PureWhite
                    )
                }
            },
            bottomBar = {
                if (!useRail && showMainNav) {
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 4.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDest == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDest = tab },
                                icon = {
                                    tab.icon?.let { Icon(it, contentDescription = tab.label) }
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Navy900,
                                    selectedTextColor = Navy900,
                                    indicatorColor = Blue100,
                                    unselectedIconColor = Slate500,
                                    unselectedTextColor = Slate500
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && showMainNav) {
                    NavigationRail(
                        containerColor = PureWhite,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        bottomTabs.forEach { tab ->
                            val selected = currentDest == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDest = tab },
                                icon = { tab.icon?.let { Icon(it, contentDescription = tab.label) } },
                                label = { Text(tab.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Navy900,
                                    selectedTextColor = Navy900,
                                    indicatorColor = Blue100,
                                    unselectedIconColor = Slate500,
                                    unselectedTextColor = Slate500
                                )
                            )
                        }
                    }
                }

                // Status bar background painted Navy900 so edge-to-edge headers merge cleanly
                Surface(
                    color = Navy900,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.statusBars)
                    ) {
                        Surface(
                            color = SurfaceApp,
                            modifier = Modifier
                                .weight(1f)
                                .then(
                                    if (!showMainNav) Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                    else Modifier
                                )
                        ) {
                            when (bootstrapState) {
                                is UiState.Loading -> LoadingBox("Menyiapkan sistem kasir FARMASI 21...")
                                is UiState.Error -> Box(modifier = Modifier.padding(16.dp)) {
                                    ErrorBanner(
                                        message = (bootstrapState as UiState.Error).message,
                                        onRetry = { viewModel.bootstrap() }
                                    )
                                }
                                is UiState.Success -> {
                                    // Strict approval gate: pending or disabled operators cannot access app screens
                                    val activeProfile = profile
                                    if (activeProfile == null || !activeProfile.active) {
                                        if (activeProfile != null) {
                                            PendingOrDisabledAccessScreen(
                                                profile = activeProfile,
                                                onRefresh = { viewModel.bootstrap() },
                                                onSignOut = doSignOut
                                            )
                                        } else {
                                            LoadingBox("Memeriksa status akses akun...")
                                        }
                                    } else {
                                        when (currentDest) {
                                            AppDestination.DASHBOARD -> DashboardScreen(
                                                profile = profile,
                                                isOwner = isOwner,
                                                summary = summary,
                                                accounts = accounts,
                                                recentTransactions = transactions,
                                                onNewTransaction = { currentDest = AppDestination.NEW_TX },
                                                onOpenHistory = { currentDest = AppDestination.HISTORY },
                                                onOpenBalance = { accId ->
                                                    balanceAccountFilter = accId
                                                    currentDest = AppDestination.BALANCE
                                                },
                                                onOpenReports = { currentDest = AppDestination.REPORTS },
                                                onSelectTransaction = { selectedTx = it },
                                                onInitializeAccounts = { viewModel.ensureAccountsInitialized() }
                                            )
                                            AppDestination.HISTORY -> HistoryScreen(
                                                transactions = transactions,
                                                onSelectTransaction = { selectedTx = it }
                                            )
                                            AppDestination.NEW_TX -> NewTransactionScreen(
                                                accounts = accounts,
                                                todayTxCount = summary.todayTxCount,
                                                settings = settings,
                                                operatorProfile = profile,
                                                isSaving = isBusy,
                                                onSave = { key, no, cust, phone, type, src, dst, nom, adm, notes, status, epoch, done ->
                                                    viewModel.saveTransaction(
                                                        key, no, cust, phone, type, src, dst, nom, adm, notes, status, epoch, done
                                                    )
                                                },
                                                onBack = { currentDest = AppDestination.DASHBOARD },
                                                onTransactionSaved = { savedTx ->
                                                    selectedTx = savedTx
                                                    currentDest = AppDestination.DASHBOARD
                                                }
                                            )
                                            AppDestination.BALANCE -> BalanceManagementScreen(
                                                accounts = accounts,
                                                movements = movements,
                                                isOwner = isOwner,
                                                initialAccountFilter = balanceAccountFilter,
                                                onClearInitialAccountFilter = { balanceAccountFilter = null },
                                                onAdjustBalance = { accId, type, amt, target, reason, notes ->
                                                    viewModel.adjustBalance(accId, type, amt, target, reason, notes)
                                                },
                                                onTransferBetweenAccounts = { fromId, toId, amt, fee, reason ->
                                                    viewModel.transferBetweenAccounts(fromId, toId, amt, fee, reason)
                                                }
                                            )
                                            AppDestination.MENU -> MenuHubScreen(
                                                profile = profile,
                                                isOwner = isOwner,
                                                onOpenReports = { currentDest = AppDestination.REPORTS },
                                                onOpenAccounts = { currentDest = AppDestination.ACCOUNTS },
                                                onOpenUsers = { currentDest = AppDestination.USERS },
                                                onOpenAudit = { currentDest = AppDestination.AUDIT },
                                                onOpenSettings = { currentDest = AppDestination.SETTINGS },
                                                onOpenProfile = { currentDest = AppDestination.PROFILE },
                                                onSignOut = doSignOut
                                            )
                                            AppDestination.REPORTS -> ReportsScreen(
                                                transactions = transactions,
                                                accounts = accounts,
                                                movements = movements,
                                                settings = settings,
                                                onMessage = { msg, isErr ->
                                                    if (isErr) viewModel.notifyError(msg) else viewModel.notifyInfo(msg)
                                                },
                                                onBack = { currentDest = AppDestination.MENU }
                                            )
                                            AppDestination.ACCOUNTS -> AccountsScreen(
                                                accounts = accounts,
                                                isOwner = isOwner,
                                                onSelectAccountMutations = { accId ->
                                                    balanceAccountFilter = accId
                                                    currentDest = AppDestination.BALANCE
                                                },
                                                onUpdateAccountInfo = { id, num, holder ->
                                                    viewModel.updateAccountInfo(id, num, holder)
                                                },
                                                onBack = { currentDest = AppDestination.MENU }
                                            )
                                            AppDestination.USERS -> UsersAndAuditScreen(
                                                users = users,
                                                auditLogs = auditLogs,
                                                currentUserId = currentUserId,
                                                isOwner = isOwner,
                                                initialTab = 0,
                                                onUpdateUserAccess = { target, role, active ->
                                                    viewModel.updateUserAccess(target, role, active)
                                                },
                                                onBack = { currentDest = AppDestination.MENU }
                                            )
                                            AppDestination.AUDIT -> UsersAndAuditScreen(
                                                users = users,
                                                auditLogs = auditLogs,
                                                currentUserId = currentUserId,
                                                isOwner = isOwner,
                                                initialTab = 1,
                                                onUpdateUserAccess = { target, role, active ->
                                                    viewModel.updateUserAccess(target, role, active)
                                                },
                                                onBack = { currentDest = AppDestination.MENU }
                                            )
                                            AppDestination.SETTINGS -> SettingsScreen(
                                                settings = settings,
                                                isOwner = isOwner,
                                                onSaveSettings = { viewModel.saveSettings(it) },
                                                onRequestBackupJson = { cb -> viewModel.exportBackupJson(cb) },
                                                onRestoreBackupJson = { json -> viewModel.restoreBackupJson(json) },
                                                onMessage = { msg, isErr ->
                                                    if (isErr) viewModel.notifyError(msg) else viewModel.notifyInfo(msg)
                                                },
                                                onBack = { currentDest = AppDestination.MENU }
                                            )
                                            AppDestination.PROFILE -> ProfileScreen(
                                                profile = profile,
                                                isOwner = isOwner,
                                                onUpdateProfile = { name, phone -> viewModel.updateOwnProfile(name, phone) },
                                                onSignOut = doSignOut,
                                                onBack = { currentDest = AppDestination.MENU }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (isApprovedMember) {
        selectedTx?.let { tx ->
        val latest = transactions.find { it.id == tx.id } ?: tx
        ReceiptAndDetailDialog(
            tx = latest,
            settings = settings,
            isOwner = isOwner,
            currentUserId = currentUserId,
            onDismiss = { selectedTx = null },
            onUpdateStatus = { newStatus, reason ->
                viewModel.updateTransactionStatus(latest, newStatus, reason) {
                    if (newStatus == com.example.data.model.TransactionStatus.DIBATALKAN) {
                        selectedTx = null
                    }
                }
            },
            onDeletePermanently = { reason ->
                viewModel.deleteTransaction(latest, reason) {
                    selectedTx = null
                }
            },
            onMessage = { msg, isErr ->
                if (isErr) viewModel.notifyError(msg) else viewModel.notifyInfo(msg)
            }
        )
        }
    }
}
