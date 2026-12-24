package com.example.ui.screens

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DnsCategory
import com.example.data.model.DnsServer
import com.example.ui.components.AddDnsDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.LtrMonoText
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

@Composable
fun ServersScreen(
    uiState: MainUiState,
    onSelectServer: (DnsServer) -> Unit,
    onFilterChange: (DnsCategory?) -> Unit,
    onBenchmarkOne: (DnsServer) -> Unit,
    onBenchmarkAll: (Boolean) -> Unit,
    onAddCustomDns: (String, String, String, String) -> Unit,
    onDeleteCustomDns: (DnsServer) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "سرورهای DNS",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "تست واقعی سرعت پاسخ و انتخاب بهترین مسیر",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onBenchmarkAll(true) },
                        enabled = !uiState.isBenchmarkingAll,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SignalCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_fastest_dns_button")
                    ) {
                        if (uiState.isBenchmarkingAll) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = ObsidianVoid
                            )
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("انتخاب سریع‌ترین", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = { onBenchmarkAll(false) },
                        enabled = !uiState.isBenchmarkingAll,
                        border = BorderStroke(1.dp, SlateCardBorder),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("benchmark_all_button")
                    ) {
                        Icon(Icons.Rounded.Speed, null, tint = SignalCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تست همه", color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = uiState.serverFilter == null,
                        onClick = { onFilterChange(null) },
                        label = { Text("همه") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCyanMuted,
                            selectedLabelColor = SignalCyan
                        )
                    )
                    DnsCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = uiState.serverFilter == cat,
                            onClick = { onFilterChange(cat) },
                            label = { Text(cat.labelFa) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCyanMuted,
                                selectedLabelColor = SignalCyan
                            )
                        )
                    }
                }
            }

            if (uiState.filteredServers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Dns,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "سروری در این دسته ثبت نشده است",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "با دکمه + می‌توانید DNS سفارشی اضافه کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 4.dp,
                        bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(uiState.filteredServers, key = { it.id }) { server ->
                        DnsServerCard(
                            server = server,
                            isSelected = server.id == uiState.selectedServer?.id,
                            isTesting = server.id in uiState.testingServerIds,
                            onSelect = { onSelectServer(server) },
                            onTest = { onBenchmarkOne(server) },
                            onDelete = if (server.isCustom) ({ onDeleteCustomDns(server) }) else null
                        )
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
                .testTag("add_dns_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "افزودن DNS سفارشی")
        }
    }

    if (showAddDialog) {
        AddDnsDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, primary, secondary, doh ->
                onAddCustomDns(name, primary, secondary, doh)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun DnsServerCard(
    server: DnsServer,
    isSelected: Boolean,
    isTesting: Boolean,
    onSelect: () -> Unit,
    onTest: () -> Unit,
    onDelete: (() -> Unit)?
) {
    val latencyColor = when {
        server.isReachable == false -> SignalCoral
        server.lastLatencyMs == null -> TextTertiary
        server.lastLatencyMs < 150 -> SignalEmerald
        server.lastLatencyMs < 400 -> SignalAmber
        else -> SignalCoral
    }

    GlassCard(
        containerColor = if (isSelected) SlateElevated else SlateSurface.copy(alpha = 0.92f),
        borderColor = if (isSelected) SignalCyan.copy(alpha = 0.65f) else SlateCardBorder,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onSelect)
            .testTag("dns_card_${server.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "انتخاب شده",
                            tint = SignalCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = server.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (server.supportsDoh) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SignalEmerald.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = SignalEmerald,
                                    modifier = Modifier.size(11.dp)
                                )
                                LtrMonoText(
                                    text = "DoH",
                                    color = SignalEmerald,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = server.providerTag,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))
                LtrMonoText(
                    text = if (server.secondaryIp.isNotBlank()) {
                        "${server.primaryIp}  •  ${server.secondaryIp}"
                    } else {
                        server.primaryIp
                    },
                    color = TextTertiary,
                    fontSize = 11.5.sp
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Column(horizontalAlignment = Alignment.End) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = latencyColor.copy(alpha = 0.14f)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        when {
                            isTesting -> CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = SignalCyan
                            )
                            server.isReachable == false -> Text(
                                text = "قطع",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalCoral
                            )
                            server.lastLatencyMs != null -> LtrMonoText(
                                text = "${server.lastLatencyMs}ms",
                                color = latencyColor,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            else -> Text(
                                text = "تست نشده",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onTest,
                        enabled = !isTesting,
                        modifier = Modifier.testTag("test_dns_${server.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = "تست سرعت ${server.name}",
                            tint = SignalCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "حذف ${server.name}",
                                tint = SignalCoral,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
