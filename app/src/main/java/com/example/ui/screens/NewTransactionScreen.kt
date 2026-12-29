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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.Account
import com.example.data.model.AppSettings
import com.example.data.model.CashTransaction
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.data.model.UserProfile
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.txTypeIcon
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MoneyStyleLarge
import com.example.ui.theme.MoneyStyleSmall
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import java.util.UUID

@Composable
fun NewTransactionScreen(
    accounts: List<Account>,
    todayTxCount: Int,
    settings: AppSettings,
    operatorProfile: UserProfile?,
    isSaving: Boolean,
    onSave: (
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
    ) -> Unit,
    onBack: () -> Unit,
    onTransactionSaved: (CashTransaction) -> Unit
) {
    var draftKey by remember { mutableStateOf(UUID.randomUUID().toString().replace("-", "").take(16)) }
    var txEpoch by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var txNumber by remember { mutableStateOf(FormatUtils.generateTxNumber(txEpoch, todayTxCount + 1)) }

    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(TransactionType.TRANSFER_BANK) }
    var sourceAccountId by remember { mutableStateOf(TransactionType.TRANSFER_BANK.defaultSourceId) }
    var destAccountId by remember { mutableStateOf(TransactionType.TRANSFER_BANK.defaultDestId) }
    var nominalRaw by remember { mutableStateOf("") }
    var adminRaw by remember { mutableStateOf(settings.defaultAdminFee.toString()) }
    var notes by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf(TransactionStatus.BERHASIL) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedType) {
        sourceAccountId = selectedType.defaultSourceId
        destAccountId = selectedType.defaultDestId
    }

    val nominal = FormatUtils.parseRupiahDigits(nominalRaw)
    val adminFee = FormatUtils.parseRupiahDigits(adminRaw)
    val totalPayment = nominal + adminFee
    val sourceAccount = accounts.find { it.id == sourceAccountId }
    val destAccount = accounts.find { it.id == destAccountId }
    val insufficientBalance = selectedStatus == TransactionStatus.BERHASIL &&
        sourceAccount != null && nominal > 0L && sourceAccount.balance < nominal

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Transaksi Baru",
            subtitle = "$txNumber • ${FormatUtils.formatDateTimeWib(txEpoch)}",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Auto Metadata Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFDBEAFE)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Nomor Transaksi Otomatis", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            Text(
                                text = txNumber,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                color = Navy900
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Operator Kasir", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            Text(
                                text = operatorProfile?.displayName ?: "-",
                                style = MaterialTheme.typography.titleSmall,
                                color = Navy900
                            )
                        }
                    }
                }
            }

            // Transaction Type Selector
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Jenis Transaksi", style = MaterialTheme.typography.titleSmall, color = Navy900)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TransactionType.entries.forEach { type ->
                            val selected = type == selectedType
                            FilterChip(
                                selected = selected,
                                onClick = { selectedType = type },
                                leadingIcon = {
                                    Icon(
                                        imageVector = txTypeIcon(type),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(type.shortLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Navy900,
                                    selectedLabelColor = PureWhite,
                                    selectedLeadingIconColor = PureWhite
                                ),
                                modifier = Modifier.testTag("tx_type_${type.name.lowercase()}")
                            )
                        }
                    }
                    Text(
                        text = selectedType.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                }
            }

            // Customer Form Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Data Pelanggan", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        OutlinedTextField(
                            value = customerName,
                            onValueChange = { customerName = it; validationError = null },
                            label = { Text("Nama Pelanggan *") },
                            placeholder = { Text("Contoh: Budi Santoso") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_customer_name_input")
                        )
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) },
                            label = { Text("Nomor HP Pelanggan (WhatsApp)") },
                            placeholder = { Text("0812xxxxxxxx") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_customer_phone_input")
                        )
                    }
                }
            }

            // Accounts Picker Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Rekening & Kas", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        AccountDropdownField(
                            label = selectedType.sourceLabel,
                            accounts = accounts,
                            selectedAccountId = sourceAccountId,
                            onSelect = { sourceAccountId = it; validationError = null },
                            deltaPreview = if (nominal > 0L && selectedStatus == TransactionStatus.BERHASIL) -nominal else null,
                            testTag = "tx_source_account"
                        )
                        AccountDropdownField(
                            label = selectedType.destLabel,
                            accounts = accounts,
                            selectedAccountId = destAccountId,
                            onSelect = { destAccountId = it; validationError = null },
                            deltaPreview = if (totalPayment > 0L && selectedStatus == TransactionStatus.BERHASIL) totalPayment else null,
                            testTag = "tx_dest_account"
                        )
                        if (insufficientBalance) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Crimson50,
                                border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Saldo ${sourceAccount?.name} saat ini (${FormatUtils.formatRupiah(sourceAccount?.balance ?: 0L)}) tidak mencukupi. Tambah saldo atau simpan sebagai Pending.",
                                    color = Crimson700,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Amounts Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Nominal & Biaya Admin", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        OutlinedTextField(
                            value = if (nominalRaw.isBlank()) "" else FormatUtils.formatDigitsWithDots(nominalRaw),
                            onValueChange = { nominalRaw = it.filter { ch -> ch.isDigit() }.take(10); validationError = null },
                            label = { Text("Nominal Transaksi (Rp) *") },
                            prefix = { Text("Rp ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_nominal_input")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(50_000L, 100_000L, 200_000L, 500_000L, 1_000_000L).forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF1F5F9),
                                    modifier = Modifier.clickable { nominalRaw = preset.toString() }
                                ) {
                                    Text(
                                        text = FormatUtils.formatCompactRupiah(preset),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Navy900,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = if (adminRaw.isBlank()) "" else FormatUtils.formatDigitsWithDots(adminRaw),
                            onValueChange = { adminRaw = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("Biaya Administrasi (Rp)") },
                            prefix = { Text("Rp ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("tx_admin_input")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(0L, 3_000L, 5_000L, 7_000L, 10_000L, 15_000L).forEach { preset ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Emerald50,
                                    modifier = Modifier.clickable { adminRaw = preset.toString() }
                                ) {
                                    Text(
                                        text = FormatUtils.formatRupiah(preset),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Emerald700,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = Slate200)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Total Pembayaran", style = MaterialTheme.typography.titleMedium, color = Navy900)
                            Text(
                                text = FormatUtils.formatRupiah(totalPayment),
                                style = MoneyStyleLarge,
                                color = Navy900
                            )
                        }
                    }
                }
            }

            // Status & Notes
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Status Transaksi", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TransactionStatus.entries.forEach { st ->
                                val selected = st == selectedStatus
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedStatus = st },
                                    label = { Text(st.label) },
                                    leadingIcon = if (selected) {
                                        { Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = when (st) {
                                            TransactionStatus.BERHASIL -> Emerald700
                                            TransactionStatus.PENDING -> Color(0xFFB45309)
                                            TransactionStatus.DIBATALKAN -> Crimson700
                                        },
                                        selectedLabelColor = PureWhite,
                                        selectedLeadingIconColor = PureWhite
                                    )
                                )
                            }
                        }
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it.take(500) },
                            label = { Text("Keterangan Tambahan (Opsional)") },
                            placeholder = { Text("No. rekening tujuan / referensi / catatan") },
                            minLines = 2,
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            // Info reminder
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(Icons.Rounded.Info, contentDescription = null, tint = Navy900, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pastikan transfer/tarik tunai manual sudah dilakukan melalui aplikasi bank/e-wallet sebelum menyimpan status Berhasil.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                }
            }

            if (validationError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Crimson50,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            color = Crimson700,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        when {
                            accounts.isEmpty() -> validationError = "Rekening belum diinisialisasi. Hubungi OWNER."
                            customerName.trim().isEmpty() -> validationError = "Nama pelanggan wajib diisi."
                            nominal <= 0L -> validationError = "Nominal transaksi harus lebih dari Rp 0."
                            sourceAccountId == destAccountId -> validationError = "Rekening sumber dan rekening tujuan tidak boleh sama."
                            insufficientBalance -> validationError = "Saldo ${sourceAccount?.name} tidak cukup untuk transaksi Berhasil."
                            else -> {
                                validationError = null
                                onSave(
                                    draftKey,
                                    txNumber,
                                    customerName,
                                    customerPhone,
                                    selectedType,
                                    sourceAccountId,
                                    destAccountId,
                                    nominal,
                                    adminFee,
                                    notes,
                                    selectedStatus,
                                    txEpoch
                                ) { savedTx ->
                                    // Reset draft key to allow next distinct transaction
                                    draftKey = UUID.randomUUID().toString().replace("-", "").take(16)
                                    txEpoch = System.currentTimeMillis()
                                    txNumber = FormatUtils.generateTxNumber(txEpoch, todayTxCount + 2)
                                    customerName = ""
                                    customerPhone = ""
                                    nominalRaw = ""
                                    notes = ""
                                    onTransactionSaved(savedTx)
                                }
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Navy900),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("save_transaction_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = PureWhite, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("MENYIMPAN...")
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SIMPAN TRANSAKSI", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun AccountDropdownField(
    label: String,
    accounts: List<Account>,
    selectedAccountId: String,
    onSelect: (String) -> Unit,
    deltaPreview: Long? = null,
    testTag: String = ""
) {
    var expanded by remember { mutableStateOf(false) }
    val selected = accounts.find { it.id == selectedAccountId }

    Box(modifier = Modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .testTag(testTag),
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, Slate200)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = Slate500)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = selected?.name ?: "Pilih Rekening",
                        style = MaterialTheme.typography.titleMedium,
                        color = Slate900
                    )
                    if (selected != null) {
                        val afterText = if (deltaPreview != null) {
                            val after = selected.balance + deltaPreview
                            val signColor = if (deltaPreview >= 0) "→ +${FormatUtils.formatRupiah(deltaPreview)}" else "→ ${FormatUtils.formatRupiah(deltaPreview)}"
                            "Saldo: ${FormatUtils.formatRupiah(selected.balance)} ($signColor = ${FormatUtils.formatRupiah(after)})"
                        } else {
                            "Saldo: ${FormatUtils.formatRupiah(selected.balance)}"
                        }
                        Text(
                            text = afterText,
                            style = MoneyStyleSmall,
                            color = when {
                                deltaPreview != null && selected.balance + deltaPreview < 0 -> Crimson700
                                deltaPreview != null && deltaPreview > 0 -> Emerald700
                                else -> Slate500
                            }
                        )
                    }
                }
                Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Pilih", tint = Navy900)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            accounts.forEach { acc ->
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(acc.name, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(FormatUtils.formatRupiah(acc.balance), color = Slate500)
                        }
                    },
                    onClick = {
                        onSelect(acc.id)
                        expanded = false
                    }
                )
            }
        }
    }
}
