package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DnsCategory(val labelFa: String) {
    GLOBAL("بین‌المللی"),
    ANTI_SANCTION("ضدتحریم / داخلی"),
    SECURITY("امنیتی / ضدتبلیغ"),
    CUSTOM("سفارشی")
}

enum class TunnelMode(val labelFa: String, val shortLabel: String) {
    DOH("DoH رمزنگاری‌شده", "DoH"),
    UDP("UDP مستقیم", "UDP"),
    DNSTT("تونل dnstt", "dnstt")
}

enum class ConnectionPhase {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    ERROR
}

data class VpnStatus(
    val phase: ConnectionPhase = ConnectionPhase.DISCONNECTED,
    val activeServerName: String = "",
    val activeEndpoint: String = "",
    val mode: TunnelMode = TunnelMode.DOH,
    val queriesSent: Long = 0L,
    val queriesSucceeded: Long = 0L,
    val queriesFailed: Long = 0L,
    val lastLatencyMs: Long? = null,
    val connectedSinceMillis: Long? = null,
    val errorMessage: String? = null
)

@Entity(tableName = "dns_servers")
data class DnsServer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val providerTag: String,
    val category: String, // DnsCategory.name
    val primaryIp: String,
    val secondaryIp: String,
    val dohUrl: String = "",
    val dotHostname: String = "",
    val lastLatencyMs: Long? = null,
    val isReachable: Boolean? = null,
    val lastTestedAt: Long? = null,
    val isCustom: Boolean = false
) {
    val categoryEnum: DnsCategory
        get() = runCatching { DnsCategory.valueOf(category) }.getOrDefault(DnsCategory.GLOBAL)

    val supportsDoh: Boolean
        get() = dohUrl.startsWith("https://")
}

@Entity(tableName = "tunnel_profiles")
data class TunnelProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val domain: String,
    val publicKeyHex: String,
    val resolverEndpoint: String,
    val transport: String, // "DoH", "DoT", "UDP"
    val mtu: Int = 1232,
    val lastCheckOk: Boolean? = null,
    val lastCheckNote: String = "",
    val lastCheckedAt: Long? = null
)

@Entity(tableName = "diagnostic_reports")
data class DiagnosticReport(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val networkType: String,
    val verdictCode: String, // "ONLINE", "NATIONAL_ONLY", "DNS_HIJACK", "OFFLINE"
    val verdictTitle: String,
    val verdictDetail: String,
    val domesticOk: Boolean,
    val domesticMs: Long?,
    val internationalOk: Boolean,
    val internationalMs: Long?,
    val dohOk: Boolean,
    val dohMs: Long?,
    val dnsMismatch: Boolean,
    val udpResolvedIp: String,
    val dohResolvedIp: String
)

enum class AppDestination(val route: String, val labelFa: String) {
    HOME("home", "اتصال"),
    SERVERS("servers", "سرورها"),
    DIAGNOSTICS("diagnostics", "عیب‌یابی"),
    TUNNEL("tunnel", "تونل")
}

data class ProbeResult(
    val ok: Boolean,
    val latencyMs: Long?,
    val detail: String = ""
)

data class TunnelReadinessResult(
    val resolverOk: Boolean,
    val resolverLatencyMs: Long?,
    val nsRecordsFound: Boolean,
    val summaryFa: String
)

data class ResolverScanResult(
    val label: String,
    val endpoint: String,
    val isDoh: Boolean,
    val ok: Boolean,
    val txtReady: Boolean,
    val latencyMs: Long?,
    val note: String
)

@Entity(tableName = "subscription_sources")
data class SubscriptionSource(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val url: String,
    val lastSyncedAt: Long? = null,
    val lastProfileCount: Int = 0,
    val lastSyncOk: Boolean? = null,
    val lastError: String = ""
)
