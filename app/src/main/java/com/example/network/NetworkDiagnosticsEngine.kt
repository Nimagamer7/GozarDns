package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.SystemClock
import com.example.data.model.DiagnosticReport
import com.example.data.model.ProbeResult
import com.example.data.model.TunnelProfile
import com.example.data.model.TunnelReadinessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Performs real connectivity probes distinguishing domestic reachability, international reachability,
 * DoH accessibility, and potential DNS hijacking/poisoning indicators.
 */
class NetworkDiagnosticsEngine(
    private val context: Context,
    private val dnsClient: DnsClient
) {
    private val probeHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(3200, TimeUnit.MILLISECONDS)
        .readTimeout(3200, TimeUnit.MILLISECONDS)
        .callTimeout(4500, TimeUnit.MILLISECONDS)
        .followRedirects(false)
        .build()

    fun getCurrentNetworkLabel(): String {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return "نامشخص"
        val active = cm.activeNetwork ?: return "قطع"
        val caps = cm.getNetworkCapabilities(active) ?: return "قطع"
        return buildString {
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> append("Wi-Fi")
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> append("اینترنت همراه")
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> append("اترنت")
                else -> append("شبکه فعال")
            }
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                append(" • VPN")
            }
        }
    }

    fun getPrivateDnsStatus(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return "پشتیبانی نمی‌شود"
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return "نامشخص"
        val active = cm.activeNetwork ?: return "نامشخص"
        val lp = cm.getLinkProperties(active) ?: return "نامشخص"
        return when {
            lp.isPrivateDnsActive -> {
                val host = lp.privateDnsServerName
                if (!host.isNullOrBlank()) "فعال ($host)" else "فعال (خودکار)"
            }
            else -> "غیرفعال"
        }
    }

    suspend fun runFullDiagnostics(): DiagnosticReport = coroutineScope {
        val networkType = getCurrentNetworkLabel()
        val hasNetwork = networkType != "قطع"

        if (!hasNetwork) {
            return@coroutineScope DiagnosticReport(
                timestamp = System.currentTimeMillis(),
                networkType = networkType,
                verdictCode = "OFFLINE",
                verdictTitle = "اتصال شبکه برقرار نیست",
                verdictDetail = "ابتدا Wi-Fi یا داده همراه گوشی را روشن کنید و دوباره بررسی بگیرید.",
                domesticOk = false,
                domesticMs = null,
                internationalOk = false,
                internationalMs = null,
                dohOk = false,
                dohMs = null,
                dnsMismatch = false,
                udpResolvedIp = "—",
                dohResolvedIp = "—"
            )
        }

        val domesticDeferred = async { probeHttp("https://www.aparat.com/") }
        val intlDeferred = async { probeHttp("https://www.google.com/generate_204") }
        val dohDeferred = async {
            dnsClient.resolveDomainDoh("https://cloudflare-dns.com/dns-query", "example.com")
        }
        val udpDeferred = async {
            dnsClient.resolveDomainUdp("1.1.1.1", "example.com", timeoutMs = 2500)
        }

        val domestic = domesticDeferred.await()
        val international = intlDeferred.await()
        val dohRes = dohDeferred.await()
        val udpRes = udpDeferred.await()

        val dohParsed = dohRes.getOrNull()?.first
        val dohMs = dohRes.getOrNull()?.second
        val dohOk = dohParsed?.isSuccess == true && dohParsed.firstIpv4 != null
        val dohIp = dohParsed?.firstIpv4 ?: "ناموفق"

        val udpParsed = udpRes.getOrNull()?.first
        val udpIp = udpParsed?.firstIpv4 ?: "ناموفق"

        val dnsMismatch = (udpParsed?.firstIpv4 != null && dohParsed?.firstIpv4 != null &&
            DnsPacketCodec.isLikelyFilteredOrPrivateIp(udpParsed.firstIpv4) &&
            !DnsPacketCodec.isLikelyFilteredOrPrivateIp(dohParsed.firstIpv4))

        val (code, title, detail) = when {
            domestic.ok && !international.ok && !dohOk -> Triple(
                "NATIONAL_ONLY",
                "احتمال اینترنت ملی یا قطعی بین‌الملل",
                "دسترسی به سایت‌های داخلی برقرار است اما مسیرهای بین‌المللی و DoH پاسخ نمی‌دهند. در این حالت تغییر DNS ساده کارساز نیست و تنها تونل DNS واقعی با سرور خارج از کشور می‌تواند ارتباط ایجاد کند."
            )
            dnsMismatch || (international.ok && udpParsed?.firstIpv4 != null && DnsPacketCodec.isLikelyFilteredOrPrivateIp(udpParsed.firstIpv4)) -> Triple(
                "DNS_HIJACK",
                "نشانه اختلال یا دستکاری DNS",
                "پاسخ DNS معمولی با آدرس غیرمعمول یا فیلترشده برمی‌گردد در حالی که DoH سالم است. فعال‌سازی حالت DoH رمزنگاری‌شده در صفحه اتصال توصیه می‌شود."
            )
            international.ok -> Triple(
                "ONLINE",
                "دسترسی بین‌الملل برقرار است",
                "هم شبکه داخلی و هم مسیرهای بین‌المللی پاسخ می‌دهند. برای حفظ پایداری و کاهش اختلال DNS می‌توانید از حالت DoH استفاده کنید."
            )
            !domestic.ok && !international.ok -> Triple(
                "OFFLINE",
                "ارتباط اینترنت برقرار نشد",
                "پاسخی از سرورهای داخلی و بین‌المللی دریافت نشد. اتصال سیم‌کارت یا مودم را بررسی کنید."
            )
            else -> Triple(
                "NATIONAL_ONLY",
                "محدودیت جزئی مسیر بین‌الملل",
                "بخشی از مسیرهای بین‌المللی با خطا مواجه شدند. فعال کردن DoH یا بررسی سرورهای ضدتحریم می‌تواند کمک کند."
            )
        }

        DiagnosticReport(
            timestamp = System.currentTimeMillis(),
            networkType = networkType,
            verdictCode = code,
            verdictTitle = title,
            verdictDetail = detail,
            domesticOk = domestic.ok,
            domesticMs = domestic.latencyMs,
            internationalOk = international.ok,
            internationalMs = international.latencyMs,
            dohOk = dohOk,
            dohMs = dohMs,
            dnsMismatch = dnsMismatch,
            udpResolvedIp = udpIp,
            dohResolvedIp = dohIp
        )
    }

    suspend fun probeTunnelReadiness(profile: TunnelProfile): TunnelReadinessResult {
        val probeNonce = ByteArray(8) { (it * 31 + 7).toByte() }
        val tunnelQname = DnsttProtocol.buildTunnelQueryDomain(probeNonce, profile.domain)
        val txtQueryPacket = DnsttProtocol.buildTxtQueryWithEdns(tunnelQname, profile.mtu)

        val resolverResult = if (profile.transport.equals("DoH", ignoreCase = true) &&
            profile.resolverEndpoint.startsWith("https://")
        ) {
            dnsClient.forwardDoh(profile.resolverEndpoint, txtQueryPacket).mapCatching { raw ->
                val parsed = DnsPacketCodec.parseDnsResponse(raw.responseBytes) ?: error("پاسخ DoH نامعتبر")
                parsed to raw.latencyMs
            }
        } else {
            val hostIp = profile.resolverEndpoint.substringBefore(':').trim()
            if (DnsPacketCodec.isValidIpv4(hostIp)) {
                dnsClient.forwardUdp(hostIp, 53, txtQueryPacket, timeoutMs = 3000).mapCatching { raw ->
                    val parsed = DnsPacketCodec.parseDnsResponse(raw.responseBytes) ?: error("پاسخ UDP نامعتبر")
                    parsed to raw.latencyMs
                }
            } else {
                Result.failure(IllegalArgumentException("نشانی Resolver نامعتبر است"))
            }
        }

        val pair = resolverResult.getOrNull()
        if (pair == null) {
            val err = resolverResult.exceptionOrNull()?.localizedMessage ?: "بدون پاسخ"
            return TunnelReadinessResult(
                resolverOk = false,
                resolverLatencyMs = null,
                nsRecordsFound = false,
                summaryFa = "عدم پاسخ Resolver ($err) به درخواست TXT/EDNS0. Resolver دیگری را با اسکنر بررسی کنید."
            )
        }

        val (parsed, latency) = pair
        val hasRecords = parsed.answerCount > 0 || parsed.nsCount > 0 || parsed.txtRecords.isNotEmpty()
        val summary = when {
            parsed.isSuccess && parsed.txtRecords.isNotEmpty() ->
                "پاسخ واقعی TXT از Resolver در ${latency}ms دریافت شد (${parsed.txtRecords.size} رکورد). مسیر برای کلاینت بومی dnstt-client آماده است."
            parsed.isSuccess && hasRecords ->
                "Resolver در ${latency}ms درخواست Base32/EDNS0 را پذیرفت (NS/Answer: ${parsed.nsCount + parsed.answerCount}). برای انتقال واقعی IP روی تونل باید هسته بومی dnstt-client و سرور dnstt-server فعال باشند."
            parsed.rcode == 3 ->
                "Resolver در ${latency}ms پاسخ NXDOMAIN داد — یعنی Resolver فعال است اما پاسخ TXT از سرور dnstt برنگشت (ممکن است سرور خاموش باشد یا رکورد NS ثبت نشده باشد)."
            parsed.isSuccess ->
                "Resolver در ${latency}ms پاسخ داد (NOERROR) ولی رکورد TXT برای این دامنه خالی بود. وضعیت dnstt-server را روی سرور بررسی کنید."
            else ->
                "Resolver در ${latency}ms پاسخ RCODE=${parsed.rcode} داد."
        }
        return TunnelReadinessResult(
            resolverOk = true,
            resolverLatencyMs = latency,
            nsRecordsFound = hasRecords,
            summaryFa = summary
        )
    }

    suspend fun scanTunnelResolvers(
        candidates: List<Pair<String, String>>
    ): List<com.example.data.model.ResolverScanResult> = coroutineScope {
        candidates.map { (label, endpoint) ->
            async {
                val isDoh = endpoint.startsWith("https://", ignoreCase = true)
                val query = DnsttProtocol.buildTxtQueryWithEdns("google.com", 1232)
                val res = if (isDoh) {
                    dnsClient.forwardDoh(endpoint, query)
                } else {
                    dnsClient.forwardUdp(endpoint, 53, query, timeoutMs = 2400)
                }
                val raw = res.getOrNull()
                if (raw == null) {
                    com.example.data.model.ResolverScanResult(
                        label = label,
                        endpoint = endpoint,
                        isDoh = isDoh,
                        ok = false,
                        txtReady = false,
                        latencyMs = null,
                        note = "بدون پاسخ"
                    )
                } else {
                    val parsed = DnsPacketCodec.parseDnsResponse(raw.responseBytes)
                    val txtOk = parsed?.isSuccess == true && parsed.txtRecords.isNotEmpty()
                    com.example.data.model.ResolverScanResult(
                        label = label,
                        endpoint = endpoint,
                        isDoh = isDoh,
                        ok = parsed != null,
                        txtReady = txtOk,
                        latencyMs = raw.latencyMs,
                        note = when {
                            txtOk -> "پاسخ TXT و EDNS0 سالم"
                            parsed?.isSuccess == true -> "پاسخ‌دهنده (بدون TXT)"
                            parsed != null -> "RCODE ${parsed.rcode}"
                            else -> "پاسخ نامعتبر"
                        }
                    )
                }
            }
        }.map { it.await() }
            .sortedWith(
                compareByDescending<com.example.data.model.ResolverScanResult> { it.txtReady }
                    .thenByDescending { it.ok }
                    .thenBy { it.latencyMs ?: Long.MAX_VALUE }
            )
    }

    private suspend fun probeHttp(url: String): ProbeResult = withContext(Dispatchers.IO) {
        val start = SystemClock.elapsedRealtime()
        runCatching {
            val req = Request.Builder()
                .url(url)
                .head()
                .header("Cache-Control", "no-cache")
                .build()
            probeHttpClient.newCall(req).execute().use { resp ->
                val ms = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                ProbeResult(ok = resp.code in 200..399, latencyMs = ms, detail = "HTTP ${resp.code}")
            }
        }.getOrElse { err ->
            ProbeResult(ok = false, latencyMs = null, detail = err.localizedMessage ?: "خطا")
        }
    }
}
