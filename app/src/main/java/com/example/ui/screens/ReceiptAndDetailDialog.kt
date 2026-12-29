package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppSettings
import com.example.data.model.CashTransaction
import com.example.data.model.TransactionStatus
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald700
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.util.PrinterAndShareUtils
import kotlinx.coroutines.launch

@Composable
fun ReceiptAndDetailDialog(
    tx: CashTransaction,
    settings: AppSettings,
    isOwner: Boolean,
    currentUserId: String,
    onDismiss: () -> Unit,
    onUpdateStatus: (TransactionStatus, String) -> Unit,
    onDeletePermanently: (String) -> Unit,
    onMessage: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var paperSize by remember { mutableStateOf(settings.printerPaperSize.ifBlank { "58" }) }
    var isPrinting by remember { mutableStateOf(false) }
    var showCancelDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var reasonInput by remember { mutableStateOf("") }

    val receiptText = remember(tx, settings, paperSize) {
        PrinterAndShareUtils.buildReceiptText(tx, settings, paperSize)
    }

    val executePrint = {
        val address = settings.printerAddress.orEmpty()
        if (address.isBlank()) {
            onMessage("Pilih printer Bluetooth thermal terlebih dahulu di menu Pengaturan.", true)
        } else {
            isPrinting = true
            scope.launch {
                PrinterAndShareUtils.printThermalReceipt(context, address, receiptText)
                    .onSuccess { onMessage("Struk berhasil dikirim ke printer thermal ${paperSize}mm.", false) }
                    .onFailure { onMessage(it.localizedMessage ?: "Gagal mencetak struk.", true) }
                isPrinting = false
            }
        }
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) executePrint()
        else onMessage("Izin Bluetooth diperlukan untuk mencetak struk thermal.", true)
    }

    val canResolvePending = tx.statusEnum() == TransactionStatus.PENDING &&
        (isOwner || tx.operatorUid == currentUserId)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .padding(vertical = 20.dp),
            shape = RoundedCornerShape(22.dp),
            color = PureWhite
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Struk & Detail Transaksi", style = MaterialTheme.typography.titleLarge, color = Navy900)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tx.txNumber, style = MaterialTheme.typography.bodySmall, color = Slate500)
                            StatusBadge(tx.statusEnum())
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Paper size selector
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ukuran Kertas:", style = MaterialTheme.typography.labelMedium, color = Slate500)
                        FilterChip(selected = paperSize == "58", onClick = { paperSize = "58" }, label = { Text("58 mm") })
                        FilterChip(selected = paperSize == "80", onClick = { paperSize = "80" }, label = { Text("80 mm") })
                    }

                    // Thermal Receipt Paper Preview
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, Slate200)
                    ) {
                        Text(
                            text = receiptText.trimEnd(),
                            fontFamily = JetBrainsMono,
                            fontSize = if (paperSize == "80") 9.sp else 11.sp,
                            lineHeight = if (paperSize == "80") 13.sp else 15.sp,
                            color = Color(0xFF0F172A),
                            modifier = Modifier.padding(14.dp)
                        )
                    }

                    // Print & WhatsApp buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                    !PrinterAndShareUtils.hasBluetoothConnectPermission(context)
                                ) {
                                    btPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                } else {
                                    executePrint()
                                }
                            },
                            enabled = !isPrinting,
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("print_receipt_button")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isPrinting) "Mencetak..." else "Cetak Struk", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                val ok = PrinterAndShareUtils.sendReceiptToWhatsApp(context, tx, settings)
                                if (!ok) onMessage("Tidak dapat membuka WhatsApp di perangkat ini.", true)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("whatsapp_receipt_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("WhatsApp", maxLines = 1)
                        }
                    }

                    // Resolve Pending Actions
                    if (canResolvePending) {
                        OutlinedButton(
                            onClick = { onUpdateStatus(TransactionStatus.BERHASIL, "Konfirmasi transaksi selesai") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Emerald700, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Tandai Berhasil (Terapkan Saldo)", color = Emerald700)
                        }
                    }

                    // Cancel / Delete Actions
                    if ((isOwner && tx.statusEnum() != TransactionStatus.DIBATALKAN) || canResolvePending) {
                        OutlinedButton(
                            onClick = { reasonInput = ""; showCancelDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Cancel, contentDescription = null, tint = Crimson700, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Batalkan Transaksi", color = Crimson700)
                        }
                    }

                    if (isOwner) {
                        TextButton(
                            onClick = { reasonInput = ""; showDeleteDialog = true },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = Crimson700, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hapus Permanen (Owner)", color = Crimson700)
                        }
                    }
                }
            }
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Batalkan Transaksi?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (tx.balanceApplied) {
                            "Saldo rekening terkait akan dikembalikan otomatis dan dicatat dalam audit log."
                        } else {
                            "Status transaksi akan diubah menjadi Dibatalkan dan dicatat dalam audit log."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Slate500
                    )
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it.take(300) },
                        label = { Text("Alasan Pembatalan *") },
                        placeholder = { Text("Mis. salah nominal / pelanggan batal") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reasonInput.trim().length >= 3) {
                            showCancelDialog = false
                            onUpdateStatus(TransactionStatus.DIBATALKAN, reasonInput.trim())
                        } else {
                            onMessage("Isi alasan pembatalan minimal 3 karakter.", true)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson700)
                ) { Text("Batalkan") }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) { Text("Kembali") }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus Permanen Transaksi?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(color = Crimson50, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "Tindakan ini hanya untuk OWNER. Jika transaksi sudah memengaruhi saldo, saldo akan dibalik otomatis sebelum dihapus.",
                            color = Crimson700,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = reasonInput,
                        onValueChange = { reasonInput = it.take(300) },
                        label = { Text("Alasan Penghapusan *") },
                        placeholder = { Text("Wajib untuk catatan audit") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (reasonInput.trim().length >= 3) {
                            showDeleteDialog = false
                            onDeletePermanently(reasonInput.trim())
                        } else {
                            onMessage("Alasan penghapusan minimal 3 karakter.", true)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Crimson700)
                ) { Text("Hapus Permanen") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Batal") }
            }
        )
    }
}
