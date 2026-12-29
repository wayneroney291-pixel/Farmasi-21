package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.FormatUtils
import com.example.data.model.AppSettings
import com.example.data.model.CashTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.charset.Charset
import java.util.UUID

data class PairedPrinter(
    val name: String,
    val address: String
)

object PrinterAndShareUtils {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(context: Context): Result<List<PairedPrinter>> {
        if (!hasBluetoothConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        val manager = context.getSystemService(BluetoothManager::class.java)
        val adapter: BluetoothAdapter = manager?.adapter
            ?: return Result.failure(IllegalStateException("Perangkat tidak mendukung Bluetooth."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Aktifkan Bluetooth terlebih dahulu."))
        }
        val devices: Set<BluetoothDevice> = adapter.bondedDevices ?: emptySet()
        return Result.success(
            devices.map {
                PairedPrinter(
                    name = it.name ?: "Printer Thermal",
                    address = it.address
                )
            }.sortedBy { it.name.lowercase() }
        )
    }

    fun buildReceiptText(
        tx: CashTransaction,
        settings: AppSettings,
        paperSizeMm: String = settings.printerPaperSize
    ): String {
        val width = if (paperSizeMm == "80") 48 else 32
        val dash = "-".repeat(width)
        val eq = "=".repeat(width)

        fun center(text: String): String {
            val trimmed = text.take(width)
            val pad = ((width - trimmed.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + trimmed
        }

        fun pair(label: String, value: String): String {
            val space = (width - label.length - value.length).coerceAtLeast(1)
            return label + " ".repeat(space) + value
        }

        val sb = StringBuilder()
        sb.appendLine(center(settings.businessName.ifBlank { "FARMASI 21" }))
        sb.appendLine(center(settings.businessSubtitle.ifBlank { "Jasa Transfer & Tarik Tunai" }))
        if (settings.address.isNotBlank()) sb.appendLine(center(settings.address))
        if (settings.phone.isNotBlank()) sb.appendLine(center("Telp/WA: ${settings.phone}"))
        sb.appendLine(eq)
        sb.appendLine(pair("No. Transaksi", tx.txNumber))
        sb.appendLine(pair("Tanggal", FormatUtils.formatDateTimeWib(tx.txEpochMillis)))
        sb.appendLine(pair("Status", tx.statusEnum().label.uppercase()))
        sb.appendLine(dash)
        sb.appendLine(pair("Pelanggan", tx.customerName.take(width - 11)))
        if (!tx.customerPhone.isNullOrBlank()) {
            sb.appendLine(pair("No. HP", tx.customerPhone))
        }
        sb.appendLine(pair("Jenis", tx.typeEnum().label))
        sb.appendLine(pair("Sumber", tx.sourceAccountName))
        sb.appendLine(pair("Tujuan", tx.destAccountName))
        sb.appendLine(dash)
        sb.appendLine(pair("Nominal", FormatUtils.formatRupiah(tx.nominal)))
        sb.appendLine(pair("Biaya Admin", FormatUtils.formatRupiah(tx.adminFee)))
        sb.appendLine(eq)
        sb.appendLine(pair("TOTAL BAYAR", FormatUtils.formatRupiah(tx.totalPayment)))
        sb.appendLine(eq)
        sb.appendLine(pair("Operator", tx.operatorName.take(width - 10)))
        if (!tx.notes.isNullOrBlank()) {
            sb.appendLine("Catatan: ${tx.notes.take(width * 2)}")
        }
        sb.appendLine(dash)
        if (settings.receiptFooter.isNotBlank()) {
            settings.receiptFooter.chunked(width).forEach { line ->
                sb.appendLine(center(line.trim()))
            }
        }
        sb.appendLine("\n\n")
        return sb.toString()
    }

    @SuppressLint("MissingPermission")
    suspend fun printThermalReceipt(
        context: Context,
        printerAddress: String,
        receiptText: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasBluetoothConnectPermission(context)) {
            return@withContext Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        val manager = context.getSystemService(BluetoothManager::class.java)
        val adapter = manager?.adapter
            ?: return@withContext Result.failure(IllegalStateException("Bluetooth tidak tersedia."))
        if (!adapter.isEnabled) {
            return@withContext Result.failure(IllegalStateException("Bluetooth belum aktif."))
        }
        if (printerAddress.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Pilih printer thermal terlebih dahulu di Pengaturan."))
        }

        var socket: BluetoothSocket? = null
        try {
            val device = adapter.getRemoteDevice(printerAddress)
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            adapter.cancelDiscovery()
            socket.connect()
            val out = socket.outputStream
            // ESC/POS initialize + align left + normal font
            out.write(byteArrayOf(0x1B, 0x40))
            out.write(byteArrayOf(0x1B, 0x61, 0x00))
            out.write(receiptText.toByteArray(Charset.forName("UTF-8")))
            // Feed 3 lines & partial cut (ignored safely on printers without cutter)
            out.write(byteArrayOf(0x1B, 0x64, 0x03))
            out.write(byteArrayOf(0x1D, 0x56, 0x41, 0x10))
            out.flush()
            Result.success(Unit)
        } catch (e: IOException) {
            Result.failure(IOException("Gagal terhubung ke printer thermal. Pastikan printer menyala & sudah dipasangkan (paired)."))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    fun buildWhatsAppMessage(tx: CashTransaction, settings: AppSettings): String {
        return buildString {
            appendLine("*${settings.businessName.ifBlank { "FARMASI 21" }}*")
            appendLine(settings.businessSubtitle.ifBlank { "Jasa Transfer Uang & Tarik Tunai" })
            appendLine("────────────────────────")
            appendLine("No. Transaksi : *${tx.txNumber}*")
            appendLine("Tanggal       : ${FormatUtils.formatDateTimeWib(tx.txEpochMillis)}")
            appendLine("Status        : *${tx.statusEnum().label.uppercase()}*")
            appendLine("────────────────────────")
            appendLine("Pelanggan     : ${tx.customerName}")
            if (!tx.customerPhone.isNullOrBlank()) {
                appendLine("No. HP        : ${tx.customerPhone}")
            }
            appendLine("Jenis         : ${tx.typeEnum().label}")
            appendLine("Dari Rekening : ${tx.sourceAccountName}")
            appendLine("Ke Rekening   : ${tx.destAccountName}")
            appendLine("────────────────────────")
            appendLine("Nominal       : ${FormatUtils.formatRupiah(tx.nominal)}")
            appendLine("Biaya Admin   : ${FormatUtils.formatRupiah(tx.adminFee)}")
            appendLine("*TOTAL BAYAR  : ${FormatUtils.formatRupiah(tx.totalPayment)}*")
            appendLine("────────────────────────")
            appendLine("Operator      : ${tx.operatorName}")
            if (!tx.notes.isNullOrBlank()) {
                appendLine("Catatan       : ${tx.notes}")
            }
            appendLine()
            append(settings.receiptFooter.ifBlank { "Terima kasih telah bertransaksi di FARMASI 21." })
        }
    }

    fun sendReceiptToWhatsApp(context: Context, tx: CashTransaction, settings: AppSettings): Boolean {
        val message = buildWhatsAppMessage(tx, settings)
        val phone = FormatUtils.normalizeWhatsappPhone(tx.customerPhone)
        val encoded = Uri.encode(message)

        return try {
            if (phone.isNotBlank()) {
                val uri = Uri.parse("https://wa.me/$phone?text=$encoded")
                val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.whatsapp")
                }
                try {
                    context.startActivity(sendIntent)
                } catch (_: Exception) {
                    val chooser = Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, message)
                        },
                        "Kirim Bukti Transaksi"
                    )
                    context.startActivity(chooser)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
