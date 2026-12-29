package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.CashTransaction
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500

@Composable
fun HistoryScreen(
    transactions: List<CashTransaction>,
    onSelectTransaction: (CashTransaction) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var dateFilterMode by remember { mutableStateOf("SEMUA") } // SEMUA, HARI_INI, MINGGU_INI, BULAN_INI
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var statusFilter by remember { mutableStateOf<TransactionStatus?>(null) }
    var operatorFilter by remember { mutableStateOf<String?>(null) }
    var showOperatorMenu by remember { mutableStateOf(false) }

    val operators by remember(transactions) {
        derivedStateOf { transactions.map { it.operatorName }.filter { it.isNotBlank() }.distinct().sorted() }
    }

    val todayKey = remember { FormatUtils.todayDateKeyWib() }
    val weekStartKey = remember { FormatUtils.startOfWeekKeyWib() }
    val monthKey = remember { FormatUtils.monthKeyWib() }

    val filtered by remember(transactions, searchQuery, dateFilterMode, typeFilter, statusFilter, operatorFilter) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            transactions.filter { tx ->
                val matchesSearch = q.isEmpty() ||
                    tx.customerName.lowercase().contains(q) ||
                    tx.txNumber.lowercase().contains(q) ||
                    (tx.customerPhone?.contains(q) == true)
                val matchesDate = when (dateFilterMode) {
                    "HARI_INI" -> tx.dateKey == todayKey
                    "MINGGU_INI" -> tx.dateKey >= weekStartKey
                    "BULAN_INI" -> tx.monthKey == monthKey
                    else -> true
                }
                val matchesType = typeFilter == null || tx.typeEnum() == typeFilter
                val matchesStatus = statusFilter == null || tx.statusEnum() == statusFilter
                val matchesOp = operatorFilter == null || tx.operatorName == operatorFilter
                matchesSearch && matchesDate && matchesType && matchesStatus && matchesOp
            }
        }
    }

    val successTotal = filtered.filter { it.statusEnum() == TransactionStatus.BERHASIL }.sumOf { it.nominal }
    val adminTotal = filtered.filter { it.statusEnum() == TransactionStatus.BERHASIL }.sumOf { it.adminFee }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Surface(color = Navy900, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Riwayat Transaksi", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                Text(
                    text = "${filtered.size} transaksi • Nominal ${FormatUtils.formatRupiah(successTotal)} • Admin ${FormatUtils.formatRupiah(adminTotal)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.8f)
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Cari nama pelanggan / no. transaksi") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Hapus pencarian")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = PureWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }
        }

        // Filter Strips
        Surface(color = PureWhite, border = BorderStroke(1.dp, Slate200), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("SEMUA" to "Semua Tanggal", "HARI_INI" to "Hari Ini", "MINGGU_INI" to "Minggu Ini", "BULAN_INI" to "Bulan Ini").forEach { (key, label) ->
                        FilterChip(
                            selected = dateFilterMode == key,
                            onClick = { dateFilterMode = key },
                            leadingIcon = if (key == "HARI_INI") {
                                { Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite, selectedLeadingIconColor = PureWhite)
                        )
                    }
                    // Operator filter dropdown chip
                    androidx.compose.foundation.layout.Box {
                        FilterChip(
                            selected = operatorFilter != null,
                            onClick = { showOperatorMenu = true },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(operatorFilter ?: "Operator") },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite, selectedLeadingIconColor = PureWhite)
                        )
                        DropdownMenu(expanded = showOperatorMenu, onDismissRequest = { showOperatorMenu = false }) {
                            DropdownMenuItem(text = { Text("Semua Operator") }, onClick = { operatorFilter = null; showOperatorMenu = false })
                            operators.forEach { op ->
                                DropdownMenuItem(text = { Text(op) }, onClick = { operatorFilter = op; showOperatorMenu = false })
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TransactionStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) }
                        )
                    }
                    TransactionType.entries.forEach { tp ->
                        FilterChip(
                            selected = typeFilter == tp,
                            onClick = { typeFilter = if (typeFilter == tp) null else tp },
                            label = { Text(tp.shortLabel) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Tidak ada transaksi ditemukan", style = MaterialTheme.typography.titleMedium, color = Navy900)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Coba ubah kata kunci pencarian atau reset filter tanggal/status.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { tx ->
                    TransactionRowCard(tx = tx, onClick = { onSelectTransaction(tx) })
                }
            }
        }
    }
}
