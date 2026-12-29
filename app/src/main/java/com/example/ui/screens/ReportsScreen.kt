package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.Account
import com.example.data.model.AppSettings
import com.example.data.model.BalanceMovement
import com.example.data.model.CashTransaction
import com.example.data.model.TransactionStatus
import com.example.ui.components.SubScreenHeader
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MoneyStyleSmall
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900
import com.example.util.ReportExportUtils

@Composable
fun ReportsScreen(
    transactions: List<CashTransaction>,
    accounts: List<Account>,
    movements: List<BalanceMovement>,
    settings: AppSettings,
    onMessage: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var periodMode by remember { mutableStateOf("HARIAN") } // HARIAN, MINGGUAN, BULANAN, TAHUNAN

    val todayKey = remember { FormatUtils.todayDateKeyWib() }
    val weekStartKey = remember { FormatUtils.startOfWeekKeyWib() }
    val monthKey = remember { FormatUtils.monthKeyWib() }
    val yearKey = remember { FormatUtils.yearKeyWib() }

    val periodLabel = when (periodMode) {
        "HARIAN" -> "Harian (${FormatUtils.formatFullDateFromKey(todayKey)})"
        "MINGGUAN" -> "Mingguan (Sejak ${FormatUtils.formatShortDateFromKey(weekStartKey)})"
        "BULANAN" -> "Bulanan ($monthKey)"
        else -> "Tahunan ($yearKey)"
    }

    val filteredTx = remember(transactions, periodMode) {
        transactions.filter { tx ->
            when (periodMode) {
                "HARIAN" -> tx.dateKey == todayKey
                "MINGGUAN" -> tx.dateKey >= weekStartKey
                "BULANAN" -> tx.monthKey == monthKey
                else -> tx.dateKey.startsWith(yearKey)
            }
        }
    }

    val filteredMoves = remember(movements, periodMode) {
        movements.filter { m ->
            when (periodMode) {
                "HARIAN" -> m.dateKey == todayKey
                "MINGGUAN" -> m.dateKey >= weekStartKey
                "BULANAN" -> m.dateKey.startsWith(monthKey)
                else -> m.dateKey.startsWith(yearKey)
            }
        }
    }

    val successTx = filteredTx.filter { it.statusEnum() == TransactionStatus.BERHASIL }
    val totalIn = successTx.sumOf { it.totalPayment }
    val totalOut = successTx.sumOf { it.nominal }
    val totalAdmin = successTx.sumOf { it.adminFee }
    val byOperator = successTx.groupBy { it.operatorName }.entries.sortedByDescending { it.value.sumOf { t -> t.adminFee } }
    val byType = successTx.groupBy { it.typeEnum().label }.entries.sortedByDescending { it.value.sumOf { t -> t.nominal } }
    val maxTypeVolume = (byType.maxOfOrNull { e -> e.value.sumOf { it.nominal } } ?: 1L).coerceAtLeast(1L)

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Laporan Keuangan",
            subtitle = periodLabel,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Period Selector
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("HARIAN" to "Harian", "MINGGUAN" to "Mingguan", "BULANAN" to "Bulanan", "TAHUNAN" to "Tahunan").forEach { (key, label) ->
                        FilterChip(
                            selected = periodMode == key,
                            onClick = { periodMode = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite)
                        )
                    }
                }
            }

            // Export Buttons
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            try {
                                val file = ReportExportUtils.generateExcelFile(context, "Laporan Keuangan", periodLabel, filteredTx, settings)
                                ReportExportUtils.shareFile(context, file, "application/vnd.ms-excel", "Ekspor Laporan Excel")
                            } catch (e: Exception) {
                                onMessage("Gagal mengekspor Excel: ${e.localizedMessage}", true)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Emerald700),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_excel_button")
                    ) {
                        Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ekspor Excel")
                    }
                    Button(
                        onClick = {
                            try {
                                val file = ReportExportUtils.generatePdfFile(context, "Laporan Keuangan", periodLabel, filteredTx, settings)
                                ReportExportUtils.shareFile(context, file, "application/pdf", "Ekspor Laporan PDF")
                            } catch (e: Exception) {
                                onMessage("Gagal mengekspor PDF: ${e.localizedMessage}", true)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Navy900),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ekspor PDF")
                    }
                }
            }

            // Cash In / Out & Admin Summary Card
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Kas Masuk, Keluar & Pendapatan Admin", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        ReportSummaryRow("Jumlah Transaksi Berhasil", "${successTx.size} / ${filteredTx.size} tx", Navy900)
                        ReportSummaryRow("Total Uang Masuk", FormatUtils.formatRupiah(totalIn), Emerald700)
                        ReportSummaryRow("Total Uang Keluar", FormatUtils.formatRupiah(totalOut), Crimson700)
                        HorizontalDivider(color = Slate200)
                        Surface(shape = RoundedCornerShape(10.dp), color = Emerald50, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Total Pendapatan Admin", style = MaterialTheme.typography.titleSmall, color = Emerald700)
                                Text(FormatUtils.formatRupiah(totalAdmin), style = MoneyStyleMedium, color = Emerald700)
                            }
                        }
                    }
                }
            }

            // Per Jenis Transaksi
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Laporan per Jenis Transaksi", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        if (byType.isEmpty()) {
                            Text("Belum ada transaksi berhasil pada periode ini.", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        } else {
                            byType.forEach { (label, list) ->
                                val vol = list.sumOf { it.nominal }
                                val adm = list.sumOf { it.adminFee }
                                val ratio = (vol.toFloat() / maxTypeVolume.toFloat()).coerceIn(0.05f, 1f)
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("$label (${list.size} tx)", style = MaterialTheme.typography.bodyMedium, color = Slate900)
                                        Text(FormatUtils.formatRupiah(vol), style = MoneyStyleSmall, color = Navy900)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(Color(0xFFE2E8F0))
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(ratio)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Navy900)
                                        )
                                    }
                                    Text("Pendapatan admin: ${FormatUtils.formatRupiah(adm)}", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                                }
                            }
                        }
                    }
                }
            }

            // Per Operator
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Laporan per Operator", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        if (byOperator.isEmpty()) {
                            Text("Belum ada data operator pada periode ini.", style = MaterialTheme.typography.bodySmall, color = Slate500)
                        } else {
                            byOperator.forEach { (opName, list) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(opName, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = Slate900)
                                        Text("${list.size} transaksi • Nominal ${FormatUtils.formatRupiah(list.sumOf { it.nominal })}", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    }
                                    Text(
                                        text = "Adm ${FormatUtils.formatRupiah(list.sumOf { it.adminFee })}",
                                        style = MoneyStyleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Emerald700
                                    )
                                }
                                HorizontalDivider(color = Slate200)
                            }
                        }
                    }
                }
            }

            // Mutasi per Rekening
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Laporan Mutasi & Saldo per Rekening (${accounts.size})", style = MaterialTheme.typography.titleSmall, color = Navy900)
                        accounts.forEach { acc ->
                            val accMoves = filteredMoves.filter { it.accountId == acc.id }
                            val mIn = accMoves.filter { it.direction == "IN" }.sumOf { it.amount }
                            val mOut = accMoves.filter { it.direction == "OUT" }.sumOf { it.amount }
                            val openingBal = (acc.balance - (mIn - mOut)).coerceAtLeast(0L)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(acc.name, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = Slate900)
                                    Text("Akhir: ${FormatUtils.formatRupiah(acc.balance)}", style = MoneyStyleSmall.copy(fontWeight = FontWeight.Bold), color = Navy900)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Awal: ${FormatUtils.formatRupiah(openingBal)}", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    Text("+${FormatUtils.formatRupiah(mIn)}", style = MaterialTheme.typography.labelSmall, color = Emerald700)
                                    Text("-${FormatUtils.formatRupiah(mOut)}", style = MaterialTheme.typography.labelSmall, color = Crimson700)
                                }
                            }
                            HorizontalDivider(color = Slate200)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportSummaryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Slate500)
        Text(value, style = MoneyStyleSmall.copy(fontWeight = FontWeight.Bold), color = valueColor)
    }
}
