package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.RemoveCircle
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.Account
import com.example.data.model.BalanceMovement
import com.example.data.model.MovementType
import com.example.ui.components.accountBrandColor
import com.example.ui.components.accountIcon
import com.example.ui.theme.Blue100
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MoneyStyleLarge
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MoneyStyleSmall
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

private enum class BalanceDialogKind {
    TOPUP, WITHDRAWAL, TRANSFER, CORRECTION
}

@Composable
fun BalanceManagementScreen(
    accounts: List<Account>,
    movements: List<BalanceMovement>,
    isOwner: Boolean,
    initialAccountFilter: String? = null,
    onClearInitialAccountFilter: () -> Unit = {},
    onAdjustBalance: (
        accountId: String,
        movementType: MovementType,
        amount: Long,
        targetNewBalance: Long?,
        reason: String,
        notes: String?
    ) -> Unit,
    onTransferBetweenAccounts: (
        fromId: String,
        toId: String,
        amount: Long,
        fee: Long,
        reason: String
    ) -> Unit
) {
    var selectedAccountFilter by remember { mutableStateOf(initialAccountFilter) }
    LaunchedEffect(initialAccountFilter) {
        if (initialAccountFilter != null) {
            selectedAccountFilter = initialAccountFilter
            onClearInitialAccountFilter()
        }
    }
    var activeDialog by remember { mutableStateOf<BalanceDialogKind?>(null) }
    var periodFilter by remember { mutableStateOf("HARI_INI") } // HARI_INI, SEMUA

    val todayKey = remember { FormatUtils.todayDateKeyWib() }
    val totalBalance = accounts.sumOf { it.balance }

    val filteredMovements = remember(movements, selectedAccountFilter, periodFilter) {
        movements.filter { m ->
            val matchAcc = selectedAccountFilter == null || m.accountId == selectedAccountFilter
            val matchDate = periodFilter == "SEMUA" || m.dateKey == todayKey
            matchAcc && matchDate
        }
    }

    // Calculate opening & closing report per account
    val reportAccounts = if (selectedAccountFilter == null) accounts else accounts.filter { it.id == selectedAccountFilter }
    val periodMovements = if (periodFilter == "SEMUA") movements else movements.filter { it.dateKey == todayKey }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Surface(color = Navy900, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Manajemen Saldo", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                Text("Total Kas & Rekening Bersama", style = MaterialTheme.typography.bodySmall, color = Blue100)
                Spacer(modifier = Modifier.height(6.dp))
                Text(FormatUtils.formatRupiah(totalBalance), style = MoneyStyleLarge, color = PureWhite)

                if (isOwner) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BalanceActionBtn(Icons.Rounded.AddCircle, "Tambah", Modifier.weight(1f)) {
                            activeDialog = BalanceDialogKind.TOPUP
                        }
                        BalanceActionBtn(Icons.Rounded.RemoveCircle, "Kurangi", Modifier.weight(1f)) {
                            activeDialog = BalanceDialogKind.WITHDRAWAL
                        }
                        BalanceActionBtn(Icons.Rounded.SwapHoriz, "Pindah", Modifier.weight(1f)) {
                            activeDialog = BalanceDialogKind.TRANSFER
                        }
                        BalanceActionBtn(Icons.Rounded.Edit, "Koreksi", Modifier.weight(1f)) {
                            activeDialog = BalanceDialogKind.CORRECTION
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Account filter chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedAccountFilter == null,
                        onClick = { selectedAccountFilter = null },
                        label = { Text("Semua Rekening") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite)
                    )
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountFilter == acc.id,
                            onClick = { selectedAccountFilter = if (selectedAccountFilter == acc.id) null else acc.id },
                            label = { Text(acc.name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite)
                        )
                    }
                }
            }

            // Opening & Closing Balance Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Laporan Saldo Awal & Akhir", style = MaterialTheme.typography.titleSmall, color = Navy900)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                FilterChip(
                                    selected = periodFilter == "HARI_INI",
                                    onClick = { periodFilter = "HARI_INI" },
                                    label = { Text("Hari Ini") }
                                )
                                FilterChip(
                                    selected = periodFilter == "SEMUA",
                                    onClick = { periodFilter = "SEMUA" },
                                    label = { Text("Semua") }
                                )
                            }
                        }

                        reportAccounts.forEach { acc ->
                            val accMoves = periodMovements.filter { it.accountId == acc.id }
                            val totalIn = accMoves.filter { it.direction == "IN" }.sumOf { it.amount }
                            val totalOut = accMoves.filter { it.direction == "OUT" }.sumOf { it.amount }
                            val netDelta = totalIn - totalOut
                            val openingBalance = (acc.balance - netDelta).coerceAtLeast(0L)
                            val code = acc.codeEnum()
                            val brand = accountBrandColor(code)

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(brand.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(accountIcon(code), contentDescription = null, tint = brand, modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(acc.name, style = MaterialTheme.typography.titleSmall, color = Slate900, modifier = Modifier.weight(1f))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Saldo Akhir", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                            Text(FormatUtils.formatRupiah(acc.balance), style = MoneyStyleMedium, color = Navy900)
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    HorizontalDivider(color = Slate200)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text("Saldo Awal", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                            Text(FormatUtils.formatRupiah(openingBalance), style = MoneyStyleSmall, color = Slate900)
                                        }
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text("Uang Masuk", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                                            Text(FormatUtils.formatRupiah(totalIn, true), style = MoneyStyleSmall, color = Emerald700)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text("Uang Keluar", style = MaterialTheme.typography.labelSmall, color = Crimson700)
                                            Text(FormatUtils.formatRupiah(-totalOut), style = MoneyStyleSmall, color = Crimson700)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Riwayat Mutasi Saldo (${filteredMovements.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy900
                )
            }

            if (filteredMovements.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada mutasi saldo untuk filter ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Slate500,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(filteredMovements, key = { it.id }) { mov ->
                    MovementRowCard(mov)
                }
            }
        }
    }

    when (activeDialog) {
        BalanceDialogKind.TOPUP -> BalanceAdjustDialog(
            title = "Tambah Saldo Rekening",
            accounts = accounts,
            kind = BalanceDialogKind.TOPUP,
            onDismiss = { activeDialog = null },
            onSubmitAdjust = { accId, amount, _, reason, notes ->
                onAdjustBalance(accId, MovementType.TOPUP, amount, null, reason, notes)
                activeDialog = null
            }
        )
        BalanceDialogKind.WITHDRAWAL -> BalanceAdjustDialog(
            title = "Kurangi Saldo Rekening",
            accounts = accounts,
            kind = BalanceDialogKind.WITHDRAWAL,
            onDismiss = { activeDialog = null },
            onSubmitAdjust = { accId, amount, _, reason, notes ->
                onAdjustBalance(accId, MovementType.WITHDRAWAL, amount, null, reason, notes)
                activeDialog = null
            }
        )
        BalanceDialogKind.CORRECTION -> BalanceAdjustDialog(
            title = "Koreksi Saldo (Opname)",
            accounts = accounts,
            kind = BalanceDialogKind.CORRECTION,
            onDismiss = { activeDialog = null },
            onSubmitAdjust = { accId, _, target, reason, notes ->
                onAdjustBalance(accId, MovementType.CORRECTION, 0L, target, reason, notes)
                activeDialog = null
            }
        )
        BalanceDialogKind.TRANSFER -> TransferAccountDialog(
            accounts = accounts,
            onDismiss = { activeDialog = null },
            onSubmit = { fromId, toId, amount, fee, reason ->
                onTransferBetweenAccounts(fromId, toId, amount, fee, reason)
                activeDialog = null
            }
        )
        null -> Unit
    }
}

@Composable
private fun BalanceActionBtn(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(56.dp)
            .clickable(onClick = onClick)
            .testTag("balance_action_${label.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = PureWhite.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.25f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = PureWhite, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = PureWhite, maxLines = 1)
        }
    }
}

@Composable
private fun MovementRowCard(mov: BalanceMovement) {
    val isIn = mov.direction == "IN"
    val bg = if (isIn) Emerald50 else Crimson50
    val fg = if (isIn) Emerald700 else Crimson700
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isIn) Icons.Rounded.SouthWest else Icons.Rounded.NorthEast,
                    contentDescription = mov.direction,
                    tint = fg,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${mov.accountName} • ${mov.movementTypeEnum().label}",
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = mov.reason,
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatFullDateFromKey(mov.dateKey)} • ${mov.operatorName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Slate500
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isIn) "+${FormatUtils.formatRupiah(mov.amount)}" else "-${FormatUtils.formatRupiah(mov.amount)}",
                    style = MoneyStyleSmall.copy(fontWeight = FontWeight.Bold),
                    color = fg
                )
                Text(
                    text = "Akhir: ${FormatUtils.formatRupiah(mov.balanceAfter)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Slate500
                )
            }
        }
    }
}

@Composable
private fun BalanceAdjustDialog(
    title: String,
    accounts: List<Account>,
    kind: BalanceDialogKind,
    onDismiss: () -> Unit,
    onSubmitAdjust: (String, Long, Long?, String, String?) -> Unit
) {
    var selectedAccId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var amountRaw by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccountDropdownField(
                    label = "Pilih Rekening",
                    accounts = accounts,
                    selectedAccountId = selectedAccId,
                    onSelect = { selectedAccId = it }
                )
                OutlinedTextField(
                    value = if (amountRaw.isBlank()) "" else FormatUtils.formatDigitsWithDots(amountRaw),
                    onValueChange = { amountRaw = it.filter { ch -> ch.isDigit() }.take(12); error = null },
                    label = {
                        Text(if (kind == BalanceDialogKind.CORRECTION) "Saldo Aktual Baru (Rp) *" else "Nominal (Rp) *")
                    },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300); error = null },
                    label = { Text("Alasan *") },
                    placeholder = { Text(if (kind == BalanceDialogKind.CORRECTION) "Mis. selisih opname kas" else "Mis. tambah modal kas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Catatan Tambahan (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error.orEmpty(), color = Crimson700, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = FormatUtils.parseRupiahDigits(amountRaw)
                    when {
                        selectedAccId.isBlank() -> error = "Pilih rekening terlebih dahulu."
                        kind != BalanceDialogKind.CORRECTION && value <= 0L -> error = "Nominal harus lebih dari 0."
                        reason.trim().length < 3 -> error = "Isi alasan minimal 3 karakter."
                        else -> onSubmitAdjust(
                            selectedAccId,
                            value,
                            if (kind == BalanceDialogKind.CORRECTION) value else null,
                            reason.trim(),
                            notes.trim().takeIf { it.isNotEmpty() }
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Navy900)
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}

@Composable
private fun TransferAccountDialog(
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onSubmit: (String, String, Long, Long, String) -> Unit
) {
    var fromId by remember { mutableStateOf(accounts.firstOrNull()?.id.orEmpty()) }
    var toId by remember { mutableStateOf(accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id.orEmpty()) }
    var amountRaw by remember { mutableStateOf("") }
    var feeRaw by remember { mutableStateOf("0") }
    var reason by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pindah Saldo Antar Rekening") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AccountDropdownField("Dari Rekening", accounts, fromId, { fromId = it; error = null })
                AccountDropdownField("Ke Rekening", accounts, toId, { toId = it; error = null })
                OutlinedTextField(
                    value = if (amountRaw.isBlank()) "" else FormatUtils.formatDigitsWithDots(amountRaw),
                    onValueChange = { amountRaw = it.filter { ch -> ch.isDigit() }.take(12); error = null },
                    label = { Text("Nominal Pemindahan (Rp) *") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = if (feeRaw.isBlank()) "" else FormatUtils.formatDigitsWithDots(feeRaw),
                    onValueChange = { feeRaw = it.filter { ch -> ch.isDigit() }.take(8) },
                    label = { Text("Biaya Admin Bank (Opsional)") },
                    prefix = { Text("Rp ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(300) },
                    label = { Text("Keterangan / Alasan") },
                    placeholder = { Text("Mis. isi ulang saldo DANA dari BSI") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) Text(error.orEmpty(), color = Crimson700, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = FormatUtils.parseRupiahDigits(amountRaw)
                    val fee = FormatUtils.parseRupiahDigits(feeRaw)
                    when {
                        fromId == toId -> error = "Rekening asal dan tujuan harus berbeda."
                        amount <= 0L -> error = "Nominal harus lebih dari 0."
                        else -> onSubmit(fromId, toId, amount, fee, reason.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Navy900)
            ) { Text("Pindahkan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } }
    )
}
