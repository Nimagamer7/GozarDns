package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ResolverScanResult
import com.example.data.model.SubscriptionSource
import com.example.data.model.TunnelProfile
import com.example.network.DnsttProtocol
import com.example.network.PublicResolversCatalog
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
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SlateSurface
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ScanFilter(val labelFa: String) {
    ALL("همه"),
    TXT_READY("آماده TXT"),
    UDP("UDP"),
    DOH("DoH")
}

@Composable
fun TunnelScreen(
    uiState: MainUiState,
    onSelectProfile: (TunnelProfile) -> Unit,
    onAddProfile: (String, String, String, String, String, Int) -> Unit,
    onDeleteProfile: (TunnelProfile) -> Unit,
    onCheckProfile: (TunnelProfile) -> Unit,
    onImportFromClipboard: (String) -> Unit,
    onAddSubscription: (String, String) -> Unit,
    onSyncSubscription: (SubscriptionSource) -> Unit,
    onSyncAllSubscriptions: () -> Unit,
    onDeleteSubscription: (SubscriptionSource) -> Unit,
    onScanResolvers: () -> Unit,
    onApplyResolverToProfile: (ResolverScanResult) -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showSubDialog by remember { mutableStateOf(false) }
    var showServerGuide by remember { mutableStateOf(false) }
    var scanFilter by remember { mutableStateOf(ScanFilter.ALL) }

    val filteredScanResults = remember(uiState.resolverScanResults, scanFilter) {
        when (scanFilter) {
            ScanFilter.ALL -> uiState.resolverScanResults
            ScanFilter.TXT_READY -> uiState.resolverScanResults.filter { it.txtReady }
            ScanFilter.UDP -> uiState.resolverScanResults.filter { !it.isDoh }
            ScanFilter.DOH -> uiState.resolverScanResults.filter { it.isDoh }
        }
    }

    fun copyText(label: String, text: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
        onCopyMessage("در حافظه کپی شد.")
    }

    fun pasteAndImport() {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (clipText.isBlank()) {
            onCopyMessage("حافظه کپی (کلیپ‌بورد) خالی است.")
        } else {
            onImportFromClipboard(clipText)
        }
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
                        text = "تونل dnstt و اشتراک‌ها",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "اسکنر ${PublicResolversCatalog.all.size} Resolver عمومی و کش آفلاین لینک‌های اشتراک",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // Quick import row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = ::pasteAndImport,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyanMuted,
                            contentColor = SignalCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_clipboard_dnstt_button")
                    ) {
                        Icon(Icons.Rounded.ContentPaste, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("از کلیپ‌بورد", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { showSubDialog = true },
                        border = BorderStroke(1.dp, SlateCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("add_subscription_button")
                    ) {
                        Icon(Icons.Rounded.CloudDownload, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("افزودن اشتراک", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            // Multi-Subscription Manager with offline caching
            item {
                GlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "لینک‌های اشتراک ذخیره‌شده",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "پروفایل‌ها پس از همگام‌سازی برای زمان قطعی به‌صورت محلی کش می‌شوند",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            if (uiState.subscriptions.isNotEmpty()) {
                                IconButton(
                                    onClick = onSyncAllSubscriptions,
                                    enabled = !uiState.isImportingSubscription,
                                    modifier = Modifier.testTag("sync_all_subscriptions_button")
                                ) {
                                    if (uiState.isImportingSubscription) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp,
                                            color = SignalCyan
                                        )
                                    } else {
                                        Icon(
                                            Icons.Rounded.CloudSync,
                                            contentDescription = "به‌روزرسانی همه اشتراک‌ها",
                                            tint = SignalCyan
                                        )
                                    }
                                }
                            }
                        }

                        if (uiState.subscriptions.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianVoid.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, SlateCardBorder)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.Link, null, tint = TextTertiary, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "لینک HTTPS اشتراک معتبر خود را با «افزودن اشتراک» ذخیره کنید.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextTertiary
                                    )
                                }
                            }
                        } else {
                            uiState.subscriptions.forEachIndexed { idx, sub ->
                                if (idx > 0) {
                                    HorizontalDivider(color = SlateCardBorder.copy(alpha = 0.5f))
                                }
                                SubscriptionRow(
                                    source = sub,
                                    isSyncing = sub.id in uiState.syncingSubscriptionIds,
                                    onSync = { onSyncSubscription(sub) },
                                    onDelete = { onDeleteSubscription(sub) }
                                )
                            }
                        }
                    }
                }
            }

            // Expanded Public Resolver TXT/EDNS0 Scanner
            item {
                GlassCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "اسکنر Resolverهای عمومی",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "بررسی هم‌زمان ${PublicResolversCatalog.all.size} Resolver برای عبور TXT/EDNS0",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Button(
                                onClick = onScanResolvers,
                                enabled = !uiState.isScanningResolvers,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SignalCyan,
                                    contentColor = ObsidianVoid
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("scan_resolvers_button")
                            ) {
                                if (uiState.isScanningResolvers) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = ObsidianVoid
                                    )
                                } else {
                                    Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("اسکن")
                            }
                        }

                        if (uiState.resolverScanResults.isNotEmpty()) {
                            val txtCount = uiState.resolverScanResults.count { it.txtReady }
                            val okCount = uiState.resolverScanResults.count { it.ok }
                            Text(
                                text = "نتیجه: $txtCount آماده TXT  •  $okCount پاسخ‌دهنده از ${uiState.resolverScanResults.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalEmerald
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ScanFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = scanFilter == f,
                                        onClick = { scanFilter = f },
                                        label = { Text(f.labelFa, style = MaterialTheme.typography.labelSmall) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalCyanMuted,
                                            selectedLabelColor = SignalCyan
                                        )
                                    )
                                }
                            }
                            HorizontalDivider(color = SlateCardBorder.copy(alpha = 0.6f))
                            if (filteredScanResults.isEmpty()) {
                                Text(
                                    text = "موردی با این فیلتر پیدا نشد.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextTertiary
                                )
                            } else {
                                filteredScanResults.take(12).forEach { res ->
                                    ResolverScanRow(
                                        result = res,
                                        hasActiveProfile = uiState.selectedTunnelProfile != null,
                                        onApply = { onApplyResolverToProfile(res) },
                                        onCopy = { copyText(res.label, res.endpoint) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                TechnicalNoticeBanner(
                    title = "پیش‌نیاز واقعی عبور از اینترنت ملی با dnstt",
                    body = "برای عبور واقعی ترافیک از بستر DNS به یک سرور dnstt-server روی VPS خارج با دامنه NS و کلید عمومی ۶۴ کاراکتری، به همراه هسته بومی کامپایل‌شده dnstt-client داخل APK نیاز است. لینک‌های اشتراک را فقط از منابع مورد اعتماد خود اضافه کنید.",
                    accent = SignalAmber,
                    icon = Icons.Rounded.Info
                )
            }

            item {
                Text(
                    text = "پروفایل‌های dnstt ذخیره‌شده (${uiState.tunnelProfiles.size})",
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
                                text = "پروفایل dnstt ثبت نشده است",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "از کلیپ‌بورد، لینک اشتراک HTTPS یا دکمه + پروفایل اضافه کنید.",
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
                        isSelected = profile.id == uiState.selectedTunnelProfile?.id,
                        isChecking = profile.id in uiState.checkingTunnelIds,
                        onSelect = { onSelectProfile(profile) },
                        onCheck = { onCheckProfile(profile) },
                        onCopy = {
                            val uri = DnsttProtocol.formatDnsttUri(
                                name = profile.name,
                                domain = profile.domain,
                                publicKeyHex = profile.publicKeyHex,
                                resolverEndpoint = profile.resolverEndpoint,
                                mtu = profile.mtu
                            )
                            copyText(profile.name, uri)
                        },
                        onDelete = { onDeleteProfile(profile) }
                    )
                }
            }

            // Expandable dnstt-server setup commands
            item {
                GlassCard(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { showServerGuide = !showServerGuide }
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Terminal, null, tint = SignalCyan, modifier = Modifier.size(20.dp))
                                Text(
                                    text = "راهنمای ساخت سرور dnstt روی VPS",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = if (showServerGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        }
                        AnimatedVisibility(visible = showServerGuide) {
                            Column(
                                modifier = Modifier.padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CommandCopyBox(
                                    title = "۱. رکوردهای DNS دامنه (در پنل دامنه)",
                                    command = "A    ns1.example.com  ->  SERVER_IP\nNS   t.example.com    ->  ns1.example.com",
                                    onCopy = { copyText("DNS Records", it) }
                                )
                                CommandCopyBox(
                                    title = "۲. ساخت کلید اختصاصی سرور",
                                    command = "dnstt-server -gen-key -privkey-file server.key -pubkey-file server.pub",
                                    onCopy = { copyText("Keygen", it) }
                                )
                                CommandCopyBox(
                                    title = "۳. اجرای سرور روی پورت 5300 و فوروارد پورت 53",
                                    command = "iptables -t nat -I PREROUTING -p udp --dport 53 -j REDIRECT --to-ports 5300\ndnstt-server -udp :5300 -privkey-file server.key t.example.com 127.0.0.1:8000",
                                    onCopy = { copyText("Start dnstt-server", it) }
                                )
                                CommandCopyBox(
                                    title = "۴. اجرای کلاینت dnstt-client روی سیستم یا اندروید",
                                    command = "dnstt-client -doh https://cloudflare-dns.com/dns-query -pubkey-file server.pub t.example.com 127.0.0.1:7000",
                                    onCopy = { copyText("Start dnstt-client", it) }
                                )
                            }
                        }
                    }
                }
            }

            item {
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

    if (showSubDialog) {
        AddSubscriptionDialog(
            onDismiss = { showSubDialog = false },
            onConfirm = { name, url ->
                onAddSubscription(name, url)
                showSubDialog = false
            }
        )
    }
}

@Composable
private fun SubscriptionRow(
    source: SubscriptionSource,
    isSyncing: Boolean,
    onSync: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MM/dd HH:mm", Locale.US) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(source.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            LtrMonoText(source.url, color = TextTertiary, fontSize = 11.sp)
            Spacer(modifier = Modifier.height(2.dp))
            val statusLine = when {
                isSyncing -> "در حال همگام‌سازی…"
                source.lastSyncOk == true -> {
                    val time = source.lastSyncedAt?.let { formatter.format(Date(it)) } ?: ""
                    "${source.lastProfileCount} پروفایل کش‌شده • $time"
                }
                source.lastSyncOk == false -> "خطا: ${source.lastError.ifBlank { "عدم دریافت" }}"
                else -> "همگام‌سازی نشده"
            }
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                color = when (source.lastSyncOk) {
                    true -> SignalEmerald
                    false -> SignalCoral
                    null -> TextSecondary
                }
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSync, enabled = !isSyncing) {
                if (isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SignalCyan)
                } else {
                    Icon(Icons.Rounded.Sync, contentDescription = "به‌روزرسانی ${source.name}", tint = SignalCyan, modifier = Modifier.size(20.dp))
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف ${source.name}", tint = SignalCoral, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun ResolverScanRow(
    result: ResolverScanResult,
    hasActiveProfile: Boolean,
    onApply: () -> Unit,
    onCopy: () -> Unit
) {
    val badgeColor = when {
        result.txtReady -> SignalEmerald
        result.ok -> SignalAmber
        else -> SignalCoral
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCopy)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(result.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                if (result.latencyMs != null) {
                    LtrMonoText(
                        text = "${result.latencyMs}ms",
                        color = badgeColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            LtrMonoText(result.endpoint, color = TextTertiary, fontSize = 10.5.sp)
            Text(result.note, style = MaterialTheme.typography.labelSmall, color = badgeColor)
        }
        if (result.ok && hasActiveProfile) {
            TextButton(onClick = onApply) {
                Text("اعمال", style = MaterialTheme.typography.labelMedium, color = SignalCyan)
            }
        } else {
            IconButton(onClick = onCopy) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی ${result.endpoint}", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun CommandCopyBox(
    title: String,
    command: String,
    onCopy: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianVoid.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, SlateCardBorder)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = SignalCyan, modifier = Modifier.weight(1f))
                IconButton(onClick = { onCopy(command) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = "کپی دستور", tint = SignalCyan, modifier = Modifier.size(18.dp))
                }
            }
            LtrMonoText(
                text = command,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
                fontSize = 10.5.sp,
                maxLines = 4
            )
        }
    }
}

@Composable
private fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateElevated,
        title = { Text("افزودن لینک اشتراک HTTPS", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "لینک اشتراک معتبر حاوی پروفایل‌های dnstt:// (متنی یا Base64) را وارد کنید تا ذخیره و برای زمان قطعی کش شود:",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("نام منبع اشتراک *") },
                    placeholder = { Text("مثلاً اشتراک شخصی") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; errorMsg = null },
                    label = { Text("آدرس HTTPS *") },
                    placeholder = { Text("https://example.com/dnstt-sub.txt") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(errorMsg.orEmpty(), color = SignalCoral, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedUrl = url.trim()
                    when {
                        name.trim().isEmpty() -> errorMsg = "نام منبع اشتراک را وارد کنید."
                        !trimmedUrl.startsWith("https://", ignoreCase = true) ->
                            errorMsg = "لینک باید با https:// شروع شود."
                        else -> onConfirm(name.trim(), trimmedUrl)
                    }
                },
                modifier = Modifier.testTag("save_subscription_button")
            ) {
                Text("ذخیره و همگام‌سازی")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
private fun TunnelProfileCard(
    profile: TunnelProfile,
    isSelected: Boolean,
    isChecking: Boolean,
    onSelect: () -> Unit,
    onCheck: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        containerColor = if (isSelected) SlateElevated else SlateSurface.copy(alpha = 0.92f),
        borderColor = if (isSelected) SignalCyan.copy(alpha = 0.65f) else SlateCardBorder,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "پروفایل فعال",
                            tint = SignalCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        LtrMonoText(text = profile.domain, color = SignalCyan, fontSize = 12.sp)
                    }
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
                    Text("تست TXT/EDNS0")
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
