package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.AppSettings
import com.example.data.model.CashTransaction
import com.example.data.model.UserProfile
import com.example.ui.components.RoleBadge
import com.example.ui.components.SubScreenHeader
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.util.PairedPrinter
import com.example.util.PrinterAndShareUtils
import kotlinx.coroutines.launch

@Composable
fun MenuHubScreen(
    profile: UserProfile?,
    isOwner: Boolean,
    onOpenReports: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenUsers: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenProfile: () -> Unit,
    onSignOut: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = Navy900, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(PureWhite.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = PureWhite, modifier = Modifier.size(26.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(profile?.displayName ?: "Pengguna", style = MaterialTheme.typography.titleLarge, color = PureWhite)
                    Text(profile?.email ?: "", style = MaterialTheme.typography.bodySmall, color = Color(0xFFDBEAFE))
                }
                RoleBadge(isOwner = isOwner)
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item { Text("Menu Utama & Administrasi", style = MaterialTheme.typography.labelLarge, color = Slate500) }
            item { MenuNavCard(Icons.Rounded.Assessment, "Laporan Keuangan", "Harian, mingguan, bulanan, tahunan, ekspor Excel & PDF", onOpenReports) }
            item { MenuNavCard(Icons.Rounded.AccountBalance, "Daftar Rekening", "12 rekening: BSI, DANA, GoPay, OVO, ShopeePay, Kas, Krom, MPS, CPS, Buku Agen, DigiPos, SeaBank", onOpenAccounts) }
            item { MenuNavCard(Icons.Rounded.Group, "Manajemen Pengguna", if (isOwner) "Kelola hak akses OWNER & OPERATOR" else "Lihat daftar akun aktif", onOpenUsers) }
            item { MenuNavCard(Icons.Rounded.History, "Audit Log", "Riwayat perubahan, pembatalan, dan koreksi saldo", onOpenAudit) }
            item { MenuNavCard(Icons.Rounded.Settings, "Pengaturan Aplikasi", "Usaha, printer thermal 58/80mm, backup & restore", onOpenSettings) }
            item { MenuNavCard(Icons.Rounded.Person, "Profil Pengguna", "Detail akun Google dan informasi operator", onOpenProfile) }
            item {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("menu_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Crimson700)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar dari Akun", color = Crimson700)
                }
            }
        }
    }
}

@Composable
private fun MenuNavCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFEFF6FF)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = Navy900, modifier = Modifier.size(22.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Slate900)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Slate500)
            }
            Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = Slate500, modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    isOwner: Boolean,
    onSaveSettings: (AppSettings) -> Unit,
    onRequestBackupJson: ((String) -> Unit) -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onMessage: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var businessName by remember(settings) { mutableStateOf(settings.businessName) }
    var subtitle by remember(settings) { mutableStateOf(settings.businessSubtitle) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var footer by remember(settings) { mutableStateOf(settings.receiptFooter) }
    var defaultAdmin by remember(settings) { mutableStateOf(settings.defaultAdminFee.toString()) }
    var paperSize by remember(settings) { mutableStateOf(settings.printerPaperSize.ifBlank { "58" }) }
    var printerName by remember(settings) { mutableStateOf(settings.printerName.orEmpty()) }
    var printerAddress by remember(settings) { mutableStateOf(settings.printerAddress.orEmpty()) }

    var showPrinterDialog by remember { mutableStateOf(false) }
    var pairedPrinters by remember { mutableStateOf<List<PairedPrinter>>(emptyList()) }
    var pendingBackupContent by remember { mutableStateOf<String?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingBackupContent
        pendingBackupContent = null
        if (uri != null && content != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                }
                onMessage("Cadangan data JSON berhasil disimpan.", false)
            } catch (e: Exception) {
                onMessage("Gagal menyimpan file backup: ${e.localizedMessage}", true)
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!json.isNullOrBlank()) {
                    onRestoreBackupJson(json)
                }
            } catch (e: Exception) {
                onMessage("Gagal membaca file backup: ${e.localizedMessage}", true)
            }
        }
    }

    val loadPrinters: () -> Unit = {
        PrinterAndShareUtils.getPairedPrinters(context)
            .onSuccess { list ->
                pairedPrinters = list
                showPrinterDialog = true
            }
            .onFailure { onMessage(it.localizedMessage ?: "Gagal memuat daftar printer.", true) }
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadPrinters()
        else onMessage("Izin Bluetooth diperlukan untuk mencari printer thermal.", true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Pengaturan",
            subtitle = if (isOwner) "Identitas, printer thermal, & cadangan data" else "Mode lihat (hanya OWNER yang dapat mengubah)",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = PureWhite, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Identitas Usaha & Struk", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        OutlinedTextField(businessName, { businessName = it.take(80) }, enabled = isOwner, label = { Text("Nama Usaha") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(subtitle, { subtitle = it.take(120) }, enabled = isOwner, label = { Text("Subjudul Usaha") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(address, { address = it.take(240) }, enabled = isOwner, label = { Text("Alamat Usaha") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(phone, { phone = it.take(40) }, enabled = isOwner, label = { Text("Nomor HP / WA Usaha") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(defaultAdmin, { defaultAdmin = it.filter { c -> c.isDigit() }.take(7) }, enabled = isOwner, label = { Text("Biaya Admin Default (Rp)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(footer, { footer = it.take(240) }, enabled = isOwner, label = { Text("Catatan Kaki Struk") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = PureWhite, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Printer Thermal Bluetooth", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Lebar Kertas:", style = MaterialTheme.typography.bodySmall, color = Slate500)
                            FilterChip(selected = paperSize == "58", onClick = { if (isOwner) paperSize = "58" }, label = { Text("58 mm") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite))
                            FilterChip(selected = paperSize == "80", onClick = { if (isOwner) paperSize = "80" }, label = { Text("80 mm") }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite))
                        }
                        Text(
                            text = if (printerName.isNotBlank()) "Terpilih: $printerName ($printerAddress)" else "Belum ada printer terpilih",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                        !PrinterAndShareUtils.hasBluetoothConnectPermission(context)
                                    ) {
                                        btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                    } else {
                                        loadPrinters()
                                    }
                                },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pilih Printer")
                            }
                            OutlinedButton(
                                onClick = {
                                    val sample = CashTransaction(
                                        txNumber = "TES-PRINT",
                                        txEpochMillis = System.currentTimeMillis(),
                                        customerName = "Uji Cetak Struk",
                                        sourceAccountName = "BSI",
                                        destAccountName = "Kas Tunai",
                                        nominal = 100_000L,
                                        adminFee = 5_000L,
                                        totalPayment = 105_000L,
                                        operatorName = "Test"
                                    )
                                    val text = PrinterAndShareUtils.buildReceiptText(sample, settings.copy(printerPaperSize = paperSize), paperSize)
                                    scope.launch {
                                        PrinterAndShareUtils.printThermalReceipt(context, printerAddress, text)
                                            .onSuccess { onMessage("Tes cetak berhasil dikirim.", false) }
                                            .onFailure { onMessage(it.localizedMessage ?: "Gagal tes cetak.", true) }
                                    }
                                },
                                enabled = printerAddress.isNotBlank(),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tes Cetak")
                            }
                        }
                    }
                }
            }

            if (isOwner) {
                item {
                    Button(
                        onClick = {
                            onSaveSettings(
                                settings.copy(
                                    businessName = businessName,
                                    businessSubtitle = subtitle,
                                    address = address,
                                    phone = phone,
                                    receiptFooter = footer,
                                    defaultAdminFee = FormatUtils.parseRupiahDigits(defaultAdmin),
                                    printerPaperSize = paperSize,
                                    printerName = printerName.ifBlank { null },
                                    printerAddress = printerAddress.ifBlank { null }
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy900),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_settings_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Pengaturan")
                    }
                }

                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = PureWhite, border = BorderStroke(1.dp, Slate200)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Pencadangan & Pemulihan Data", style = MaterialTheme.typography.titleSmall, color = Navy900)
                            Text(
                                text = "Simpan cadangan seluruh rekening, transaksi, mutasi, dan pengaturan ke file JSON lokal, atau pulihkan dari file cadangan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        onRequestBackupJson { json ->
                                            pendingBackupContent = json
                                            saveBackupLauncher.launch("Backup_Farmasi21_${FormatUtils.todayDateKeyWib()}.json")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Backup")
                                }
                                OutlinedButton(
                                    onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Restore")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrinterDialog) {
        AlertDialog(
            onDismissRequest = { showPrinterDialog = false },
            title = { Text("Pilih Printer Bluetooth") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (pairedPrinters.isEmpty()) {
                        Text("Tidak ada printer Bluetooth yang terpasang. Pasangkan (pair) printer di Pengaturan Bluetooth HP terlebih dahulu.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        pairedPrinters.forEach { p ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Slate200),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        printerName = p.name
                                        printerAddress = p.address
                                        showPrinterDialog = false
                                    }
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(p.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(p.address, style = MaterialTheme.typography.labelSmall, color = Slate500)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPrinterDialog = false }) { Text("Tutup") } }
        )
    }
}

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    isOwner: Boolean,
    onUpdateProfile: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var displayName by remember(profile) { mutableStateOf(profile?.displayName.orEmpty()) }
    var phone by remember(profile) { mutableStateOf(profile?.phone.orEmpty()) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Profil Pengguna",
            subtitle = profile?.email.orEmpty(),
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(shape = RoundedCornerShape(18.dp), color = PureWhite, border = BorderStroke(1.dp, Slate200)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEFF6FF)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Navy900, modifier = Modifier.size(36.dp))
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(profile?.displayName ?: "-", style = MaterialTheme.typography.titleLarge, color = Navy900)
                        Text(profile?.email ?: "-", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        Spacer(modifier = Modifier.height(8.dp))
                        RoleBadge(isOwner = isOwner)
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = PureWhite, border = BorderStroke(1.dp, Slate200)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ubah Informasi Profil", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        OutlinedTextField(displayName, { displayName = it.take(120) }, label = { Text("Nama Tampilan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(phone, { phone = it.take(30) }, label = { Text("Nomor HP Operator") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = { onUpdateProfile(displayName, phone) },
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Simpan Profil")
                        }
                    }
                }
            }

            item {
                Surface(shape = RoundedCornerShape(16.dp), color = Crimson50, border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.25f))) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onSignOut)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = Crimson700)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Keluar dari Akun Google", style = MaterialTheme.typography.labelLarge, color = Crimson700)
                    }
                }
            }
        }
    }
}
