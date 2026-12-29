package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.FormatUtils
import com.example.data.model.Account
import com.example.data.model.AccountCode
import com.example.data.model.CashTransaction
import com.example.data.model.UserProfile
import com.example.ui.DailyTrendPoint
import com.example.ui.DashboardSummary
import com.example.ui.components.RoleBadge
import com.example.ui.components.TransactionRowCard
import com.example.ui.components.accountBrandColor
import com.example.ui.components.accountCategoryLabel
import com.example.ui.components.accountIcon
import com.example.ui.theme.Blue100
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.MoneyStyleLarge
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

@Composable
fun DashboardScreen(
    profile: UserProfile?,
    isOwner: Boolean,
    summary: DashboardSummary,
    accounts: List<Account>,
    recentTransactions: List<CashTransaction>,
    onNewTransaction: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenBalance: (String?) -> Unit,
    onOpenReports: () -> Unit,
    onSelectTransaction: (CashTransaction) -> Unit,
    onInitializeAccounts: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Navy Header
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Navy950, Navy900, Navy800))
                    )
                    .padding(horizontal = 16.dp, vertical = 18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "FARMASI 21",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                            Text(
                                text = "Halo, ${profile?.displayName ?: "Operator"} • ${FormatUtils.formatDateWib(System.currentTimeMillis())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Blue100,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        RoleBadge(isOwner = isOwner)
                    }

                    // Total Kas Bersama Card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite.copy(alpha = 0.11f),
                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.18f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = Blue100,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Total Kas & Rekening Bersama",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Blue100
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = FormatUtils.formatRupiah(summary.totalCashAndBank),
                                style = MoneyStyleLarge,
                                color = PureWhite
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onNewTransaction,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = PureWhite,
                                        contentColor = Navy900
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_new_tx_button")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Transaksi Baru", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onOpenBalance(null) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                    border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.35f)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("dashboard_balance_button")
                                ) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kelola Saldo", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Prompt Owner if any of the 12 accounts have not been added yet (non-destructive additive setup)
        if (accounts.size < AccountCode.entries.size && isOwner) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Blue100)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (accounts.isEmpty()) "Siapkan 12 Rekening Bersama" else "Lengkapi Rekening (${accounts.size}/${AccountCode.entries.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = Navy900
                            )
                            Text(
                                text = "Tambahkan rekening baru (Krom, MPS, CPS, Buku Agen, DigiPos, SeaBank) tanpa mengubah transaksi lama.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(onClick = onInitializeAccounts, colors = ButtonDefaults.buttonColors(containerColor = Navy900)) {
                            Text("Aktifkan")
                        }
                    }
                }
            }
        }

        // KPI Stats Today (2x2 Grid)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Ringkasan Hari Ini (WIB)",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy900
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Total Transaksi",
                        value = "${summary.todayTxCount}",
                        subtitle = "${summary.todaySuccessCount} berhasil • ${summary.todayPendingCount} pending",
                        icon = Icons.Rounded.ReceiptLong,
                        accentBg = Color(0xFFEFF6FF),
                        accentFg = Navy900,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Pendapatan Admin",
                        value = FormatUtils.formatRupiah(summary.todayAdminIncome),
                        subtitle = "Keuntungan jasa hari ini",
                        icon = Icons.Rounded.TrendingUp,
                        accentBg = Emerald50,
                        accentFg = Emerald700,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiCard(
                        title = "Uang Masuk",
                        value = FormatUtils.formatRupiah(summary.todayMoneyIn),
                        subtitle = "Nominal + biaya admin",
                        icon = Icons.Rounded.SouthWest,
                        accentBg = Emerald50,
                        accentFg = Emerald700,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        title = "Uang Keluar",
                        value = FormatUtils.formatRupiah(summary.todayMoneyOut),
                        subtitle = "Nominal pokok transaksi",
                        icon = Icons.Rounded.NorthEast,
                        accentBg = Crimson50,
                        accentFg = Crimson700,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 7-day Chart Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(18.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, Slate200)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Grafik Transaksi 7 Hari",
                                style = MaterialTheme.typography.titleMedium,
                                color = Navy900
                            )
                            Text(
                                text = "Volume transaksi berhasil (WIB)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFEFF6FF),
                            modifier = Modifier.clickable(onClick = onOpenReports)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Assessment, contentDescription = null, tint = Navy900, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Laporan", style = MaterialTheme.typography.labelSmall, color = Navy900)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    WeeklyTrendBarChart(points = summary.last7Days)
                }
            }
        }

        // Live 12 Account Balances
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saldo Rekening & Kas (${accounts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Navy900
                    )
                    Text(
                        text = "Lihat mutasi",
                        style = MaterialTheme.typography.labelMedium,
                        color = Navy900,
                        modifier = Modifier
                            .clickable { onOpenBalance(null) }
                            .padding(vertical = 4.dp)
                    )
                }

                accounts.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { acc ->
                            AccountMiniCard(
                                account = acc,
                                modifier = Modifier.weight(1f),
                                onClick = { onOpenBalance(acc.id) }
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Recent transactions header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Transaksi Terbaru",
                    style = MaterialTheme.typography.titleMedium,
                    color = Navy900
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable(onClick = onOpenHistory)
                        .padding(vertical = 4.dp)
                ) {
                    Text("Semua", style = MaterialTheme.typography.labelMedium, color = Navy900)
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = Navy900,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (recentTransactions.isEmpty()) {
            item {
                val emptyPreview = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_empty_tx_1798559548214)
                } else null
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, Slate200)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = R.drawable.img_empty_tx_1798559548214,
                            contentDescription = "Belum ada transaksi",
                            placeholder = emptyPreview,
                            error = emptyPreview,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .aspectRatio(4f / 3f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Belum ada transaksi tercatat",
                            style = MaterialTheme.typography.titleMedium,
                            color = Navy900
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Pastikan saldo rekening sudah diisi melalui Manajemen Saldo, lalu catat transaksi pertama Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Slate500
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onNewTransaction,
                            colors = ButtonDefaults.buttonColors(containerColor = Navy900),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Catat Transaksi Pertama")
                        }
                    }
                }
            }
        } else {
            items(recentTransactions.take(6), key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    onClick = { onSelectTransaction(tx) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun KpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentBg: Color,
    accentFg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentFg, modifier = Modifier.size(17.dp))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MoneyStyleMedium,
                color = Slate900,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Slate500,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountMiniCard(
    account: Account,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val code = account.codeEnum()
    val brandColor = accountBrandColor(code)
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200)
    ) {
        Column(modifier = Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(brandColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = accountIcon(code),
                        contentDescription = account.name,
                        tint = brandColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = account.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Slate900,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = FormatUtils.formatRupiah(account.balance),
                style = MoneyStyleMedium,
                color = Navy900,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = accountCategoryLabel(account.category),
                style = MaterialTheme.typography.labelSmall,
                color = Slate500
            )
        }
    }
}

@Composable
private fun WeeklyTrendBarChart(points: List<DailyTrendPoint>) {
    if (points.isEmpty()) return
    val maxVal = (points.maxOfOrNull { it.volume } ?: 0L).coerceAtLeast(1L)
    val hasAnyData = points.any { it.volume > 0L }

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = points.size
                val slotWidth = size.width / count
                val barWidth = (slotWidth * 0.48f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height - 10.dp.toPx()

                // Horizontal guide lines
                val lineColor = Color(0xFFE2E8F0)
                listOf(0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = chartHeight * (1f - frac) + 4.dp.toPx()
                    drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                points.forEachIndexed { i, p ->
                    val centerX = slotWidth * i + slotWidth / 2f
                    val ratio = if (hasAnyData) (p.volume.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) else 0f
                    val barH = (ratio * (chartHeight - 6.dp.toPx())).coerceAtLeast(if (p.volume > 0) 6.dp.toPx() else 3.dp.toPx())
                    val topY = chartHeight - barH + 4.dp.toPx()
                    drawRoundRect(
                        color = if (i == points.lastIndex) Color(0xFF0B1F44) else if (p.volume > 0) Color(0xFF1D4ED8) else Color(0xFFCBD5E1),
                        topLeft = Offset(centerX - barWidth / 2f, topY),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEach { p ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = p.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = Slate500,
                        maxLines = 1
                    )
                    if (p.count > 0) {
                        Text(
                            text = "${p.count} tx",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Navy900
                        )
                    }
                }
            }
        }
        if (!hasAnyData) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Grafik akan terisi otomatis setelah transaksi berhasil dicatat.",
                style = MaterialTheme.typography.bodySmall,
                color = Slate500
            )
        }
    }
}
