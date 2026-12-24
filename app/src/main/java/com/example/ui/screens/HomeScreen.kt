package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ConnectionPhase
import com.example.data.model.TunnelMode
import com.example.ui.components.GlassCard
import com.example.ui.components.LtrMonoText
import com.example.ui.components.RadarPowerOrb
import com.example.ui.components.TechnicalNoticeBanner
import com.example.ui.components.TelemetryTile
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalCyanMuted
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SlateCardBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.MainUiState
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onToggleConnection: () -> Unit,
    onSelectMode: (TunnelMode) -> Unit,
    onNavigateToServers: () -> Unit,
    onNavigateToDiagnostics: () -> Unit,
    onNavigateToTunnel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val vpn = uiState.vpnStatus
    val selected = uiState.selectedServer
    val activeProfile = uiState.selectedTunnelProfile
    val isDnsttMode = uiState.tunnelMode == TunnelMode.DNSTT
    val isCheckingActiveProfile = activeProfile != null && activeProfile.id in uiState.checkingTunnelIds

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_radar_backdrop_1798116093845)
    } else null

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vpn.phase, vpn.connectedSinceMillis) {
        if (vpn.phase == ConnectionPhase.CONNECTED && vpn.connectedSinceMillis != null) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val uptimeFormatted = remember(vpn.connectedSinceMillis, nowMillis, vpn.phase) {
        val since = vpn.connectedSinceMillis
        if (vpn.phase == ConnectionPhase.CONNECTED && since != null) {
            val totalSec = ((nowMillis - since) / 1000L).coerceAtLeast(0L)
            val m = totalSec / 60L
            val s = totalSec % 60L
            "%02d:%02d".format(m, s)
        } else {
            "00:00"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AsyncImage(
            model = R.drawable.img_radar_backdrop_1798116093845,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.45f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to ObsidianVoid.copy(alpha = 0.72f),
                        1f to ObsidianVoid
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Gozar Dns",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "مدیریت DoH، اسکنر Resolver و پروفایل dnstt",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SlateElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, SlateCardBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wifi,
                                contentDescription = null,
                                tint = SignalCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = uiState.currentNetworkLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Status Pill
                val orbPhase = when {
                    isDnsttMode && isCheckingActiveProfile -> ConnectionPhase.CONNECTING
                    else -> vpn.phase
                }
                val (statusColor, statusText) = when {
                    isDnsttMode && isCheckingActiveProfile ->
                        SignalCyan to "در حال ارسال تست واقعی TXT/EDNS0…"
                    isDnsttMode && activeProfile == null ->
                        SignalAmber to "پروفایل dnstt انتخاب نشده"
                    isDnsttMode && activeProfile?.lastCheckOk == true ->
                        SignalAmber to "Resolver سالم — نیازمند هسته بومی dnstt"
                    isDnsttMode ->
                        SignalCyan to "حالت تست آمادگی تونل dnstt"
                    vpn.phase == ConnectionPhase.CONNECTED ->
                        SignalEmerald to "متصل — هدایت DNS فعال است"
                    vpn.phase == ConnectionPhase.CONNECTING ->
                        SignalCyan to "در حال راه‌اندازی رابط DNS…"
                    vpn.phase == ConnectionPhase.ERROR ->
                        SignalCoral to (vpn.errorMessage ?: "خطا در برقراری اتصال")
                    else -> TextSecondary to "آماده اتصال"
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor)
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Central animated power orb
                RadarPowerOrb(
                    phase = orbPhase,
                    onClick = onToggleConnection
                )

                Spacer(modifier = Modifier.height(4.dp))

                // 3-way Protocol Mode Selector (DoH / UDP / dnstt)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TunnelMode.entries.forEach { mode ->
                        val isSelected = uiState.tunnelMode == mode
                        val enabled = when (mode) {
                            TunnelMode.DOH -> vpn.phase != ConnectionPhase.CONNECTED && (selected?.supportsDoh == true)
                            TunnelMode.UDP -> vpn.phase != ConnectionPhase.CONNECTED
                            TunnelMode.DNSTT -> vpn.phase != ConnectionPhase.CONNECTED
                        }
                        FilterChip(
                            selected = isSelected,
                            enabled = enabled,
                            onClick = { onSelectMode(mode) },
                            leadingIcon = {
                                Icon(
                                    imageVector = when (mode) {
                                        TunnelMode.DOH -> Icons.Rounded.Lock
                                        TunnelMode.UDP -> Icons.Rounded.Dns
                                        TunnelMode.DNSTT -> Icons.Rounded.Hub
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = mode.labelFa,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyanMuted,
                                selectedLabelColor = SignalCyan,
                                selectedLeadingIconColor = SignalCyan
                            ),
                            modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}")
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Active Resolver / Active dnstt Profile Card
                GlassCard(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = if (isDnsttMode) onNavigateToTunnel else onNavigateToServers)
                        .testTag("active_server_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SignalCyanMuted.copy(alpha = 0.7f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isDnsttMode) Icons.Rounded.Hub else Icons.Rounded.Dns,
                                        contentDescription = null,
                                        tint = SignalCyan,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (isDnsttMode) {
                                    Text(
                                        text = activeProfile?.name ?: "پروفایل dnstt اضافه کنید",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    LtrMonoText(
                                        text = activeProfile?.domain ?: "dnstt://domain?pubkey=...",
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                } else {
                                    Text(
                                        text = selected?.name ?: "در حال بارگذاری…",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    LtrMonoText(
                                        text = if (uiState.tunnelMode == TunnelMode.DOH && selected?.supportsDoh == true) {
                                            selected.dohUrl
                                        } else {
                                            selected?.primaryIp ?: "—"
                                        },
                                        color = TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isDnsttMode) "مدیریت" else "تغییر",
                                style = MaterialTheme.typography.labelMedium,
                                color = SignalCyan
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "تغییر",
                                tint = SignalCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Live Telemetry Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryTile(
                        label = "درخواست‌ها",
                        value = "${vpn.queriesSucceeded}/${vpn.queriesSent}",
                        icon = Icons.Rounded.QueryStats,
                        accent = SignalCyan,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        label = "تأخیر آخرین پاسخ",
                        value = (vpn.lastLatencyMs ?: selected?.lastLatencyMs)?.let { "${it}ms" } ?: "—",
                        icon = Icons.Rounded.Speed,
                        accent = SignalEmerald,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryTile(
                        label = "مدت اتصال",
                        value = uptimeFormatted,
                        icon = Icons.Rounded.Timer,
                        accent = SignalAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNavigateToDiagnostics,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyanMuted,
                            contentColor = SignalCyan
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_diagnostics_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NetworkCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("بررسی قطعی", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onNavigateToTunnel,
                        border = BorderStroke(1.dp, SlateCardBorder),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_tunnel_button")
                    ) {
                        Text(
                            text = "پروفایل و اسکنر",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live dnstt probe result when available in dnstt mode
                AnimatedVisibility(
                    visible = isDnsttMode && !uiState.activeDnsttProbeSummary.isNullOrBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column {
                        TechnicalNoticeBanner(
                            title = "نتیجه آخرین تست واقعی dnstt TXT",
                            body = uiState.activeDnsttProbeSummary.orEmpty(),
                            accent = if (activeProfile?.lastCheckOk == true) SignalEmerald else SignalCoral,
                            icon = Icons.Rounded.Hub
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                }

                TechnicalNoticeBanner(
                    title = "وضعیت واقعی تونل dnstt",
                    body = "در Gozar Dns پروتکل Base32/TXT/EDNS0، ایمپورت لینک dnstt:// و اشتراک HTTPS، اسکنر Resolver و راهنمای ساخت سرور dnstt اضافه شده است. برای عبور واقعی کل ترافیک اینترنت ملی به سرور dnstt-server روی VPS خارج از کشور و کامپایل هسته بومی dnstt-client (با Go/NDK) نیاز است.",
                    accent = SignalAmber,
                    icon = Icons.Rounded.Hub
                )

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
