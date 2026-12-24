package com.example.network

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Executes real UDP port-53 DNS queries and RFC 8484 DNS-over-HTTPS (DoH) queries.
 */
class DnsClient(
    private val httpClient: OkHttpClient = defaultHttpClient()
) {

    data class RawDnsResult(
        val responseBytes: ByteArray,
        val latencyMs: Long
    )

    suspend fun forwardUdp(
        serverIp: String,
        port: Int = 53,
        queryBytes: ByteArray,
        timeoutMs: Int = 3000,
        protectSocket: ((DatagramSocket) -> Boolean)? = null
    ): Result<RawDnsResult> = withContext(Dispatchers.IO) {
        runCatching {
            val start = SystemClock.elapsedRealtime()
            DatagramSocket().use { socket ->
                socket.soTimeout = timeoutMs
                protectSocket?.invoke(socket)
                val target = InetAddress.getByName(serverIp.trim())
                socket.send(DatagramPacket(queryBytes, queryBytes.size, target, port))
                val recvBuf = ByteArray(4096)
                val recvPacket = DatagramPacket(recvBuf, recvBuf.size)
                socket.receive(recvPacket)
                val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                RawDnsResult(recvBuf.copyOf(recvPacket.length), latency)
            }
        }
    }

    suspend fun forwardDoh(
        dohUrl: String,
        queryBytes: ByteArray
    ): Result<RawDnsResult> = withContext(Dispatchers.IO) {
        runCatching {
            val start = SystemClock.elapsedRealtime()
            val body = queryBytes.toRequestBody(DNS_MESSAGE_MEDIA_TYPE)
            val request = Request.Builder()
                .url(dohUrl.trim())
                .post(body)
                .header("Accept", "application/dns-message")
                .header("Cache-Control", "no-cache")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                val bytes = response.body?.bytes() ?: error("Empty DoH body")
                val latency = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                RawDnsResult(bytes, latency)
            }
        }
    }

    suspend fun resolveDomainUdp(
        serverIp: String,
        domain: String,
        queryType: Int = DnsPacketCodec.TYPE_A,
        timeoutMs: Int = 2800
    ): Result<Pair<DnsPacketCodec.ParsedDnsResponse, Long>> {
        val query = DnsPacketCodec.buildDnsQuery(domain, queryType)
        return forwardUdp(serverIp, 53, query, timeoutMs).mapCatching { raw ->
            val parsed = DnsPacketCodec.parseDnsResponse(raw.responseBytes)
                ?: error("Invalid DNS reply")
            parsed to raw.latencyMs
        }
    }

    suspend fun resolveDomainDoh(
        dohUrl: String,
        domain: String,
        queryType: Int = DnsPacketCodec.TYPE_A
    ): Result<Pair<DnsPacketCodec.ParsedDnsResponse, Long>> {
        val query = DnsPacketCodec.buildDnsQuery(domain, queryType)
        return forwardDoh(dohUrl, query).mapCatching { raw ->
            val parsed = DnsPacketCodec.parseDnsResponse(raw.responseBytes)
                ?: error("Invalid DoH reply")
            parsed to raw.latencyMs
        }
    }

    companion object {
        private val DNS_MESSAGE_MEDIA_TYPE = "application/dns-message".toMediaType()

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(3500, TimeUnit.MILLISECONDS)
            .readTimeout(4000, TimeUnit.MILLISECONDS)
            .writeTimeout(3500, TimeUnit.MILLISECONDS)
            .callTimeout(5000, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }
}
