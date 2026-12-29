package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.AccountCode
import com.example.data.model.CashTransaction
import com.example.data.model.TransactionStatus
import com.example.data.model.TransactionType
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.BsiColor
import com.example.ui.theme.BukuAgenColor
import com.example.ui.theme.CashColor
import com.example.ui.theme.CpsColor
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.DanaColor
import com.example.ui.theme.DigiPosColor
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GopayColor
import com.example.ui.theme.KromColor
import com.example.ui.theme.MoneyStyleMedium
import com.example.ui.theme.MpsColor
import com.example.ui.theme.Navy900
import com.example.ui.theme.OvoColor
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SeaBankColor
import com.example.ui.theme.ShopeePayColor
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

fun accountBrandColor(code: AccountCode): Color = when (code) {
    AccountCode.BSI -> BsiColor
    AccountCode.DANA -> DanaColor
    AccountCode.GOPAY -> GopayColor
    AccountCode.OVO -> OvoColor
    AccountCode.SHOPEEPAY -> ShopeePayColor
    AccountCode.KAS_TUNAI -> CashColor
    AccountCode.KROM -> KromColor
    AccountCode.MPS -> MpsColor
    AccountCode.CPS -> CpsColor
    AccountCode.BUKU_AGEN -> BukuAgenColor
    AccountCode.DIGIPOS -> DigiPosColor
    AccountCode.SEABANK -> SeaBankColor
}

fun accountIcon(code: AccountCode): ImageVector = when (code) {
    AccountCode.BSI, AccountCode.KROM, AccountCode.SEABANK -> Icons.Rounded.AccountBalance
    AccountCode.KAS_TUNAI -> Icons.Rounded.Payments
    AccountCode.MPS -> Icons.Rounded.Storefront
    AccountCode.CPS -> Icons.Rounded.PointOfSale
    AccountCode.BUKU_AGEN -> Icons.Rounded.MenuBook
    AccountCode.DIGIPOS -> Icons.Rounded.PhoneAndroid
    else -> Icons.Rounded.AccountBalanceWallet
}

fun accountCategoryLabel(category: String): String = when (category) {
    "BANK" -> "Rekening Bank"
    "EWALLET" -> "Dompet Digital"
    "AGEN" -> "Layanan Agen"
    else -> "Uang Tunai"
}

fun txTypeIcon(type: TransactionType): ImageVector = when (type) {
    TransactionType.TRANSFER_BANK -> Icons.Rounded.AccountBalance
    TransactionType.TRANSFER_EWALLET -> Icons.Rounded.AccountBalanceWallet
    TransactionType.TARIK_TUNAI -> Icons.Rounded.Payments
    TransactionType.SETOR_TUNAI -> Icons.Rounded.SwapHoriz
    TransactionType.PEMBAYARAN_LAINNYA -> Icons.Rounded.ReceiptLong
}

@Composable
fun SubScreenHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Surface(
        color = Navy900,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Kembali",
                    tint = PureWhite
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = PureWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFDBEAFE),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
    }
}

@Composable
fun StatusBadge(status: TransactionStatus) {
    val (bg, fg) = when (status) {
        TransactionStatus.BERHASIL -> Emerald50 to Emerald700
        TransactionStatus.PENDING -> Amber50 to Amber700
        TransactionStatus.DIBATALKAN -> Crimson50 to Crimson700
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun RoleBadge(isOwner: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (isOwner) Color(0xFFFEF3C7) else Color(0xFFE0F2FE)
    ) {
        Text(
            text = if (isOwner) "OWNER" else "OPERATOR",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isOwner) Color(0xFF92400E) else Color(0xFF075985),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: CashTransaction,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = tx.typeEnum()
    val status = tx.statusEnum()
    val accent = when (status) {
        TransactionStatus.BERHASIL -> Emerald700
        TransactionStatus.PENDING -> Amber700
        TransactionStatus.DIBATALKAN -> Crimson700
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = PureWhite,
        border = BorderStroke(1.dp, Slate200)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.1f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = txTypeIcon(type),
                    contentDescription = type.label,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tx.customerName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Slate900,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(status)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${type.shortLabel} • ${tx.sourceAccountName} → ${tx.destAccountName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${tx.txNumber} • ${FormatUtils.formatTimeWib(tx.txEpochMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Slate500,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatRupiah(tx.nominal),
                    style = MoneyStyleMedium,
                    color = Navy900
                )
                Text(
                    text = "Adm ${FormatUtils.formatRupiah(tx.adminFee)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Emerald700
                )
            }
        }
    }
}

@Composable
fun LoadingBox(label: String = "Memuat data...") {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Navy900)
            Spacer(modifier = Modifier.height(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Slate500)
        }
    }
}

@Composable
fun ErrorBanner(message: String, onRetry: (() -> Unit)? = null) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Crimson50,
        border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Crimson700
            )
            if (onRetry != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Coba lagi",
                    style = MaterialTheme.typography.labelLarge,
                    color = Navy900,
                    modifier = Modifier
                        .clickable(onClick = onRetry)
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}
