package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.TunnelProfile
import com.example.ui.components.AddTunnelProfileDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.LtrMonoText
import com.example.ui.components.TechnicalNoticeBanner
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanMuted
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateCardBorder
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.MainUiState

@Composable
fun TunnelScreen(
    uiState: MainUiState,
    onAddProfile: (String, String, String, String, String, Int) -> Unit,
    onDeleteProfile: (TunnelProfile) -> Unit,
    onCheckProfile: (TunnelProfile) -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        onCopyMessage("«$text» کپی شد.")
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 14.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "پروفایل تونل DNS و راهنما",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "مدیریت و آزمایش آمادگی Resolver برای dnstt",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                TechnicalNoticeBanner(
                    title = "پیش‌نیاز واقعی DNS Tunnel در اینترنت ملی",
                    body = "برای عبور دادن ترافیک اینترنت بین‌الملل از بستر DNS، باید یک سرور خارج از کشور با سرویس dnstt-server، یک دامنه دارای رکورد NS به آن سرور و کلید عمومی ۶۴ کاراکتری داشته باشید. این بخش پروفایل‌ها را ذخیره، اعتبارسنجی و پاسخ‌دهی Resolver را روی شبکه واقعی آزمایش می‌کند. اجرای کپسوله‌سازی کامل بسته‌های IP نیازمند هسته بومی dnstt-client است.",
                    accent = SignalAmber,
                    icon = Icons.Rounded.Info
                )
            }

            item {
                Text(
                    text = "پروفایل‌های ذخیره‌شده",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (uiState.tunnelProfiles.isEmpty()) {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Hub,
                                contentDescription = null,
                                tint = TextTertiary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "پروفایل تونلی اضافه نشده است",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "با دکمه + اطلاعات دامنه NS، Resolver و کلید عمومی سرور خود را ذخیره کنید.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
            } else {
                items(uiState.tunnelProfiles, key = { it.id }) { profile ->
                    TunnelProfileCard(
                        profile = profile,
                        isChecking = profile.id in uiState.checkingTunnelIds,
                        onCheck = { onCheckProfile(profile) },
                        onCopy = {
                            val summary = "dnstt://${profile.domain}?resolver=${profile.resolverEndpoint}&pubkey=${profile.publicKeyHex}&mtu=${profile.mtu}"
                            copyText(profile.name, summary)
                        },
                        onDelete = { onDeleteProfile(profile) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "تنظیم سریع Private DNS اندروید (DoT)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item {
                GlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "برای استفاده همیشگی بدون روشن ماندن VPN، یکی از آدرس‌های زیر را در «تنظیمات ← شبکه ← Private DNS» گوشی وارد کنید:",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        DotCopyRow("Cloudflare", "one.one.one.one") { copyText("Cloudflare DoT", it) }
                        HorizontalDivider(color = SlateCardBorder.copy(alpha = 0.5f))
                        DotCopyRow("Google", "dns.google") { copyText("Google DoT", it) }
                        HorizontalDivider(color = SlateCardBorder.copy(alpha = 0.5f))
                        DotCopyRow("Quad9", "dns.quad9.net") { copyText("Quad9 DoT", it) }
                        HorizontalDivider(color = SlateCardBorder.copy(alpha = 0.5f))
                        DotCopyRow("AdGuard", "dns.adguard-dns.com") { copyText("AdGuard DoT", it) }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = SignalCyan,
            contentColor = ObsidianVoid,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(20.dp)
                .testTag("add_tunnel_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "افزودن پروفایل تونل")
        }
    }

    if (showAddDialog) {
        AddTunnelProfileDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, domain, pubKey, resolver, transport, mtu ->
                onAddProfile(name, domain, pubKey, resolver, transport, mtu)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun TunnelProfileCard(
    profile: TunnelProfile,
    isChecking: Boolean,
    onCheck: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    LtrMonoText(text = profile.domain, color = SignalCyan, fontSize = 12.sp)
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SignalCyanMuted.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, SignalCyan.copy(alpha = 0.35f))
                ) {
                    LtrMonoText(
                        text = profile.transport,
                        color = SignalCyan,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            LtrMonoText(
                text = "Resolver: ${profile.resolverEndpoint}  •  MTU ${profile.mtu}",
                color = TextSecondary,
                fontSize = 11.sp
            )
            LtrMonoText(
                text = "Key: ${profile.publicKeyHex.take(16)}…${profile.publicKeyHex.takeLast(8)}",
                color = TextTertiary,
                fontSize = 11.sp
            )

            if (profile.lastCheckNote.isNotBlank()) {
                val ok = profile.lastCheckOk == true
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = (if (ok) SignalEmerald else SignalCoral).copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = if (ok) SignalEmerald else SignalCoral,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = profile.lastCheckNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onCheck,
                    enabled = !isChecking,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalCyanMuted,
                        contentColor = SignalCyan
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = SignalCyan
                        )
                    } else {
                        Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("تست آمادگی Resolver")
                }
                Row {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "کپی URI پروفایل",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "حذف پروفایل",
                            tint = SignalCoral,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DotCopyRow(
    name: String,
    host: String,
    onCopy: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            LtrMonoText(host, color = SignalCyan, fontSize = 12.sp)
        }
        IconButton(onClick = { onCopy(host) }) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "کپی $host",
                tint = SignalCyan,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}
