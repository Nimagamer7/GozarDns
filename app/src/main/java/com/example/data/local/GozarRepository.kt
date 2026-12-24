package com.example.data.local

import com.example.data.model.DiagnosticReport
import com.example.data.model.DnsCategory
import com.example.data.model.DnsServer
import com.example.data.model.SubscriptionSource
import com.example.data.model.TunnelProfile
import com.example.network.DnsClient
import kotlinx.coroutines.flow.Flow

class GozarRepository(
    private val dnsDao: DnsDao,
    private val tunnelDao: TunnelDao,
    private val subscriptionDao: SubscriptionDao,
    private val diagnosticDao: DiagnosticDao,
    private val dnsClient: DnsClient
) {
    val dnsServers: Flow<List<DnsServer>> = dnsDao.observeAll()
    val tunnelProfiles: Flow<List<TunnelProfile>> = tunnelDao.observeAll()
    val subscriptions: Flow<List<SubscriptionSource>> = subscriptionDao.observeAll()
    val recentDiagnostics: Flow<List<DiagnosticReport>> = diagnosticDao.observeRecent()

    suspend fun seedDefaultsIfEmpty() {
        if (dnsDao.count() > 0) return
        dnsDao.insertAll(defaultServers())
    }

    suspend fun benchmarkServer(server: DnsServer): Pair<Boolean, Long?> {
        val result = if (server.supportsDoh) {
            dnsClient.resolveDomainDoh(server.dohUrl, "example.com")
        } else {
            dnsClient.resolveDomainUdp(server.primaryIp, "example.com", timeoutMs = 2400)
        }
        val latency = result.getOrNull()?.second
        val ok = result.isSuccess && result.getOrNull()?.first?.isSuccess == true
        dnsDao.updateBenchmark(
            id = server.id,
            latencyMs = if (ok) latency else null,
            reachable = ok,
            testedAt = System.currentTimeMillis()
        )
        return ok to if (ok) latency else null
    }

    suspend fun addCustomServer(server: DnsServer): Long = dnsDao.insert(server.copy(isCustom = true))

    suspend fun deleteServer(server: DnsServer) {
        if (server.isCustom) dnsDao.delete(server)
    }

    suspend fun addTunnelProfile(profile: TunnelProfile): Long = tunnelDao.insert(profile)

    suspend fun upsertTunnelProfile(profile: TunnelProfile): Long {
        val existing = tunnelDao.findByIdentity(profile.domain, profile.publicKeyHex)
        return if (existing != null) {
            tunnelDao.update(
                existing.copy(
                    name = profile.name,
                    resolverEndpoint = profile.resolverEndpoint,
                    transport = profile.transport,
                    mtu = profile.mtu
                )
            )
            existing.id
        } else {
            tunnelDao.insert(profile)
        }
    }

    suspend fun updateTunnelResolver(id: Long, endpoint: String, transport: String) {
        tunnelDao.updateResolver(id, endpoint, transport)
    }

    suspend fun deleteTunnelProfile(profile: TunnelProfile) = tunnelDao.delete(profile)

    suspend fun updateTunnelCheck(id: Long, ok: Boolean, note: String) {
        tunnelDao.updateCheckResult(id, ok, note, System.currentTimeMillis())
    }

    suspend fun addSubscription(name: String, url: String): Long {
        return subscriptionDao.insert(SubscriptionSource(name = name.trim(), url = url.trim()))
    }

    suspend fun deleteSubscription(source: SubscriptionSource) = subscriptionDao.delete(source)

    suspend fun updateSubscriptionSync(id: Long, count: Int, ok: Boolean, error: String = "") {
        subscriptionDao.updateSyncResult(
            id = id,
            syncedAt = System.currentTimeMillis(),
            count = count,
            ok = ok,
            error = error
        )
    }

    suspend fun saveDiagnosticReport(report: DiagnosticReport): Long = diagnosticDao.insert(report)

    suspend fun clearDiagnostics() = diagnosticDao.clearAll()

    companion object {
        fun defaultServers(): List<DnsServer> = listOf(
            DnsServer(
                name = "Cloudflare",
                providerTag = "بین‌المللی • بسیار سریع",
                category = DnsCategory.GLOBAL.name,
                primaryIp = "1.1.1.1",
                secondaryIp = "1.0.0.1",
                dohUrl = "https://cloudflare-dns.com/dns-query",
                dotHostname = "one.one.one.one"
            ),
            DnsServer(
                name = "Google Public DNS",
                providerTag = "بین‌المللی • پایدار",
                category = DnsCategory.GLOBAL.name,
                primaryIp = "8.8.8.8",
                secondaryIp = "8.8.4.4",
                dohUrl = "https://dns.google/dns-query",
                dotHostname = "dns.google"
            ),
            DnsServer(
                name = "Quad9",
                providerTag = "حفاظت از بدافزار و حریم خصوصی",
                category = DnsCategory.SECURITY.name,
                primaryIp = "9.9.9.9",
                secondaryIp = "149.112.112.112",
                dohUrl = "https://dns.quad9.net/dns-query",
                dotHostname = "dns.quad9.net"
            ),
            DnsServer(
                name = "AdGuard DNS",
                providerTag = "مسدودسازی تبلیغات و ردیاب‌ها",
                category = DnsCategory.SECURITY.name,
                primaryIp = "94.140.14.14",
                secondaryIp = "94.140.15.15",
                dohUrl = "https://dns.adguard-dns.com/dns-query",
                dotHostname = "dns.adguard-dns.com"
            ),
            DnsServer(
                name = "شکن (Shecan)",
                providerTag = "داخلی • مناسب دسترسی به تحریم‌شده‌ها",
                category = DnsCategory.ANTI_SANCTION.name,
                primaryIp = "178.22.122.100",
                secondaryIp = "185.51.200.2",
                dohUrl = "https://free.shecan.ir/dns-query",
                dotHostname = ""
            ),
            DnsServer(
                name = "الکترو (Electro)",
                providerTag = "داخلی • مناسب بازی و سرویس‌های خارجی",
                category = DnsCategory.ANTI_SANCTION.name,
                primaryIp = "78.157.42.100",
                secondaryIp = "78.157.42.101",
                dohUrl = "",
                dotHostname = ""
            ),
            DnsServer(
                name = "۴۰۳ آنلاین (403.online)",
                providerTag = "داخلی • رفع محدودیت تحریم",
                category = DnsCategory.ANTI_SANCTION.name,
                primaryIp = "10.202.10.202",
                secondaryIp = "10.202.10.102",
                dohUrl = "",
                dotHostname = ""
            ),
            DnsServer(
                name = "بگذر (Begzar)",
                providerTag = "داخلی • سرویس‌دهنده ضدتحریم",
                category = DnsCategory.ANTI_SANCTION.name,
                primaryIp = "185.55.226.26",
                secondaryIp = "185.55.225.25",
                dohUrl = "",
                dotHostname = ""
            )
        )
    }
}
