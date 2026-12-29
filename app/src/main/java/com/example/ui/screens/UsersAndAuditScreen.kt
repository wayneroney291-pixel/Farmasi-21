package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.FormatUtils
import com.example.data.model.ApprovalStatus
import com.example.data.model.AuditLog
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.RoleBadge
import com.example.ui.components.SubScreenHeader
import com.example.ui.theme.Amber50
import com.example.ui.theme.Amber700
import com.example.ui.theme.Blue100
import com.example.ui.theme.Blue50
import com.example.ui.theme.Crimson50
import com.example.ui.theme.Crimson700
import com.example.ui.theme.Emerald50
import com.example.ui.theme.Emerald700
import com.example.ui.theme.Navy900
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Slate200
import com.example.ui.theme.Slate500
import com.example.ui.theme.Slate900

@Composable
fun PendingOrDisabledAccessScreen(
    profile: UserProfile,
    onRefresh: () -> Unit,
    onSignOut: () -> Unit
) {
    val isPending = profile.approvalStatusEnum() == ApprovalStatus.PENDING
    val accentColor = if (isPending) Amber700 else Crimson700
    val accentBg = if (isPending) Amber50 else Crimson50
    val icon = if (isPending) Icons.Rounded.HourglassTop else Icons.Rounded.Block
    val title = if (isPending) "Menunggu Persetujuan OWNER" else "Akses Akun Dinonaktifkan"
    val description = if (isPending) {
        "Akun Google Anda telah terdaftar sebagai calon OPERATOR, tetapi belum dapat mengakses transaksi, saldo 12 rekening, maupun data usaha hingga disetujui oleh OWNER."
    } else {
        "Akses akun Anda saat ini dinonaktifkan oleh OWNER. Anda tidak dapat melihat atau mencatat transaksi sampai OWNER mengaktifkan kembali akun ini."
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, Slate200),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(accentBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = Navy900,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Slate500,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Blue50,
                    border = BorderStroke(1.dp, Blue100),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = Navy900,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName.ifBlank { "Calon Operator" },
                                style = MaterialTheme.typography.titleSmall,
                                color = Slate900
                            )
                            Text(
                                text = profile.email,
                                style = MaterialTheme.typography.bodySmall,
                                color = Slate500
                            )
                        }
                        UserApprovalStatusPill(status = profile.approvalStatusEnum())
                    }
                }

                if (isPending) {
                    Text(
                        text = "Halaman ini akan terbuka otomatis begitu OWNER menyetujui akun Anda.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Emerald700,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = onRefresh,
                    colors = ButtonDefaults.buttonColors(containerColor = Navy900, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("refresh_approval_status_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Periksa Status Persetujuan")
                }

                OutlinedButton(
                    onClick = onSignOut,
                    border = BorderStroke(1.dp, Slate200),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pending_sign_out_button")
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = null,
                        tint = Crimson700,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Keluar Akun", color = Crimson700)
                }
            }
        }
    }
}

@Composable
private fun UserApprovalStatusPill(status: ApprovalStatus) {
    val (bg, fg, label) = when (status) {
        ApprovalStatus.PENDING -> Triple(Amber50, Amber700, "Menunggu")
        ApprovalStatus.APPROVED -> Triple(Emerald50, Emerald700, "Aktif")
        ApprovalStatus.DISABLED -> Triple(Crimson50, Crimson700, "Nonaktif")
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.25f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun UsersAndAuditScreen(
    users: List<UserProfile>,
    auditLogs: List<AuditLog>,
    currentUserId: String,
    isOwner: Boolean,
    initialTab: Int = 0,
    onUpdateUserAccess: (UserProfile, UserRole, Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var tab by remember { mutableIntStateOf(initialTab) }
    val pendingCount = remember(users) {
        users.count { it.approvalStatusEnum() == ApprovalStatus.PENDING }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenHeader(
            title = if (tab == 0) "Manajemen Pengguna" else "Catatan Audit Log",
            subtitle = if (tab == 0) {
                if (pendingCount > 0) "${users.size} akun • $pendingCount menunggu persetujuan"
                else "${users.size} akun terdaftar"
            } else "${auditLogs.size} aktivitas tercatat",
            onBack = onBack
        )

        TabRow(selectedTabIndex = tab, containerColor = PureWhite, contentColor = Navy900) {
            Tab(
                selected = tab == 0,
                onClick = { tab = 0 },
                text = {
                    Text(if (pendingCount > 0) "Pengguna ($pendingCount)" else "Pengguna")
                }
            )
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Audit Log") })
        }

        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (pendingCount > 0) Amber50 else Blue50,
                        border = BorderStroke(1.dp, if (pendingCount > 0) Amber700.copy(alpha = 0.3f) else Blue100),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (pendingCount > 0) {
                                "Ada $pendingCount operator baru yang menunggu persetujuan OWNER. Sebelum disetujui, mereka tidak dapat mengakses transaksi maupun saldo 12 rekening."
                            } else {
                                "Setiap akun Google baru akan berstatus Menunggu Persetujuan dan tidak dapat mengakses transaksi atau saldo hingga disetujui oleh OWNER."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pendingCount > 0) Amber700 else Navy900,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                items(users, key = { it.userId }) { user ->
                    val isSelf = user.userId == currentUserId
                    val isUserOwner = user.roleEnum() == UserRole.OWNER
                    val status = user.approvalStatusEnum()
                    val isPending = status == ApprovalStatus.PENDING
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, if (isPending) Amber700.copy(alpha = 0.45f) else Slate200),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(if (isPending) Amber50 else Blue50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isPending) Icons.Rounded.HourglassTop else Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = if (isPending) Amber700 else Navy900
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = user.displayName + if (isSelf) " (Anda)" else "",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Slate900
                                    )
                                    Text(user.email, style = MaterialTheme.typography.bodySmall, color = Slate500)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    UserApprovalStatusPill(status = status)
                                }
                                RoleBadge(isOwner = isUserOwner)
                            }
                            if (isOwner && !isSelf) {
                                if (isPending) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onUpdateUserAccess(user, UserRole.OPERATOR, true) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Emerald700,
                                                contentColor = PureWhite
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("approve_user_${user.userId}")
                                        ) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Setujui")
                                        }
                                        OutlinedButton(
                                            onClick = { onUpdateUserAccess(user, UserRole.OPERATOR, false) },
                                            border = BorderStroke(1.dp, Crimson700.copy(alpha = 0.5f)),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("reject_user_${user.userId}")
                                        ) {
                                            Icon(Icons.Rounded.Block, contentDescription = null, tint = Crimson700, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Tolak", color = Crimson700)
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            FilterChip(
                                                selected = isUserOwner,
                                                onClick = { onUpdateUserAccess(user, UserRole.OWNER, user.active) },
                                                label = { Text("OWNER") },
                                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite)
                                            )
                                            FilterChip(
                                                selected = !isUserOwner,
                                                onClick = { onUpdateUserAccess(user, UserRole.OPERATOR, user.active) },
                                                label = { Text("OPERATOR") },
                                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Navy900, selectedLabelColor = PureWhite)
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = if (user.active) "Aktif" else "Nonaktif",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (user.active) Emerald700 else Crimson700
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Switch(
                                                checked = user.active,
                                                onCheckedChange = { active -> onUpdateUserAccess(user, user.roleEnum(), active) },
                                                modifier = Modifier.testTag("toggle_active_${user.userId}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (auditLogs.isEmpty()) {
                    item {
                        Text("Belum ada aktivitas audit tercatat.", style = MaterialTheme.typography.bodyMedium, color = Slate500)
                    }
                } else {
                    items(auditLogs, key = { it.id }) { log ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PureWhite,
                            border = BorderStroke(1.dp, Slate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFEFF6FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.History, contentDescription = null, tint = Navy900, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.action.replace("_", " "), style = MaterialTheme.typography.titleSmall, color = Navy900)
                                    Text(log.summary, style = MaterialTheme.typography.bodySmall, color = Slate900)
                                    Text("Alasan: ${log.reason}", style = MaterialTheme.typography.labelSmall, color = Slate500)
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${log.actorName} (${log.actorRole}) • ${FormatUtils.formatFullDateFromKey(log.dateKey)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Slate500
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
