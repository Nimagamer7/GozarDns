package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DiagnosticReport
import com.example.ui.components.GlassCard
import com.example.ui.components.LtrMonoText
import com.example.ui.components.TechnicalNoticeBanner
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalAmberMuted
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCoralMuted
import com.example.ui.theme.SignalCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldMuted
import com.example.ui.theme.SlateCardBorder
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.viewmodel.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    uiState: MainUiState,
    onRunDiagnostics: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "عیب‌یابی شبکه",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "تشخیص زنده اینترنت ملی، قطعی بین‌الملل و دستکاری DNS",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            item {
                GlassCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("نوع اتصال فعلی", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(
                                uiState.currentNetworkLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = SignalCyan
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            color = SlateCardBorder.copy(alpha = 0.6f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Private DNS سیستم", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text(
                                uiState.privateDnsStatus,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onRunDiagnostics,
                            enabled = !uiState.isRunningDiagnostics,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCyan,
                                contentColor = ObsidianVoid
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("run_diagnostics_button")
                        ) {
                            if (uiState.isRunningDiagnostics) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = ObsidianVoid
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("در حال آزمایش مسیرها…")
                            } else {
                                Icon(Icons.Rounded.NetworkCheck, null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("شروع بررسی زنده")
                            }
                        }
                    }
                }
            }

            val latest = uiState.latestReport
            if (latest == null) {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = TextTertiary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "هنوز گزارشی ثبت نشده است",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextSecondary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "با زدن «شروع بررسی زنده»، دسترسی داخلی، بین‌الملل، DoH و مقایسه پاسخ DNS آزمایش می‌شود.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
            } else {
                item {
                    val (accent, bg, icon) = when (latest.verdictCode) {
                        "ONLINE" -> Triple(SignalEmerald, SignalEmeraldMuted.copy(alpha = 0.45f), Icons.Rounded.CheckCircle)
                        "DNS_HIJACK" -> Triple(SignalAmber, SignalAmberMuted.copy(alpha = 0.45f), Icons.Rounded.Security)
                        "NATIONAL_ONLY" -> Triple(SignalAmber, SignalAmberMuted.copy(alpha = 0.45f), Icons.Rounded.WarningAmber)
                        else -> Triple(SignalCoral, SignalCoralMuted.copy(alpha = 0.45f), Icons.Rounded.Cancel)
                    }
                    TechnicalNoticeBanner(
                        title = latest.verdictTitle,
                        body = latest.verdictDetail,
                        accent = accent,
                        containerColor = bg,
                        icon = icon
                    )
                }

                item {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "نتایج آخرین آزمایش",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            ProbeRow("دسترسی سایت‌های داخلی", latest.domesticOk, latest.domesticMs)
                            ProbeRow("دسترسی اینترنت بین‌الملل", latest.internationalOk, latest.internationalMs)
                            ProbeRow("دسترسی به DoH رمزنگاری‌شده", latest.dohOk, latest.dohMs)
                            HorizontalDivider(color = SlateCardBorder.copy(alpha = 0.6f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("پاسخ UDP (1.1.1.1)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                LtrMonoText(
                                    text = latest.udpResolvedIp,
                                    color = if (latest.dnsMismatch) SignalAmber else MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("پاسخ DoH (Cloudflare)", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                LtrMonoText(
                                    text = latest.dohResolvedIp,
                                    color = if (latest.dohOk) SignalEmerald else SignalCoral
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.diagnosticHistory.size > 1) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تاریخچه بررسی‌ها",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = onClearHistory) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "پاک کردن تاریخچه",
                                tint = TextSecondary
                            )
                        }
                    }
                }
                items(uiState.diagnosticHistory.drop(1), key = { it.id }) { report ->
                    HistoryRow(report)
                }
            }
        }
    }
}

@Composable
private fun ProbeRow(
    label: String,
    ok: Boolean,
    latencyMs: Long?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                contentDescription = null,
                tint = if (ok) SignalEmerald else SignalCoral,
                modifier = Modifier.size(18.dp)
            )
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
        if (ok && latencyMs != null) {
            LtrMonoText(
                text = "${latencyMs}ms",
                color = SignalEmerald,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        } else {
            Text("ناموفق", style = MaterialTheme.typography.labelSmall, color = SignalCoral)
        }
    }
}

@Composable
private fun HistoryRow(report: DiagnosticReport) {
    val formatter = remember { SimpleDateFormat("HH:mm  •  MM/dd", Locale.US) }
    val statusColor: Color = when (report.verdictCode) {
        "ONLINE" -> SignalEmerald
        "DNS_HIJACK", "NATIONAL_ONLY" -> SignalAmber
        else -> SignalCoral
    }
    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(report.verdictTitle, style = MaterialTheme.typography.titleSmall, color = statusColor)
                Spacer(modifier = Modifier.height(2.dp))
                Text(report.networkType, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, SlateCardBorder),
                color = Color.Transparent
            ) {
                LtrMonoText(
                    text = formatter.format(Date(report.timestamp)),
                    color = TextTertiary,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
