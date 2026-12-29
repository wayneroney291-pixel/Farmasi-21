package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.Account
import com.example.ui.components.SubScreenHeader
import com.example.ui.components.accountBrandColor
import com.example.ui.components.accountCategoryLabel
import com.example.ui.components.accountIcon
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

@Composable
fun AccountsScreen(
    accounts: List<Account>,
    isOwner: Boolean,
    onSelectAccountMutations: (String) -> Unit,
    onUpdateAccountInfo: (accountId: String, accountNumber: String, holderName: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var editingAccount by remember { mutableStateOf<Account?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = "Daftar Rekening & Kas",
            subtitle = "${accounts.size} rekening aktif digunakan bersama",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(accounts, key = { it.id }) { acc ->
                val code = acc.codeEnum()
                val brand = accountBrandColor(code)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAccountMutations(acc.id) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(brand.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(accountIcon(code), contentDescription = acc.name, tint = brand, modifier = Modifier.size(22.dp))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(acc.name, style = MaterialTheme.typography.titleMedium, color = Slate900)
                            Text(
                                text = when (acc.category) {
                                    "BANK" -> "Bank • ${acc.accountNumber?.ifBlank { "No. rekening belum diisi" } ?: "No. rekening belum diisi"}"
                                    "EWALLET" -> "E-Wallet • ${acc.accountNumber?.ifBlank { "No. HP belum diisi" } ?: "No. HP belum diisi"}"
                                    "AGEN" -> "${accountCategoryLabel(acc.category)} • ${acc.accountNumber?.ifBlank { "ID agen/akun belum diisi" } ?: "ID agen/akun belum diisi"}"
                                    else -> "Kas Tunai Bersama"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                            if (!acc.holderName.isNullOrBlank()) {
                                Text("a.n. ${acc.holderName}", style = MaterialTheme.typography.labelSmall, color = Slate500)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(FormatUtils.formatRupiah(acc.balance), style = MoneyStyleMedium, color = Navy900)
                        }
                        if (isOwner) {
                            IconButton(onClick = { editingAccount = acc }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit rekening", tint = Navy900)
                            }
                        }
                    }
                }
            }
        }
    }

    editingAccount?.let { acc ->
        var number by remember(acc.id) { mutableStateOf(acc.accountNumber.orEmpty()) }
        var holder by remember(acc.id) { mutableStateOf(acc.holderName.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editingAccount = null },
            title = { Text("Edit ${acc.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it.take(60) },
                        label = {
                            Text(
                                when (acc.category) {
                                    "EWALLET" -> "Nomor HP Akun"
                                    "AGEN" -> "ID Agen / Nomor Akun"
                                    else -> "Nomor Rekening"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = holder,
                        onValueChange = { holder = it.take(100) },
                        label = { Text("Atas Nama") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateAccountInfo(acc.id, number, holder)
                        editingAccount = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Navy900)
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingAccount = null }) { Text("Batal") }
            }
        )
    }
}
