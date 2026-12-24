package com.example.network

import java.io.ByteArrayOutputStream
import kotlin.random.Random

/**
 * Pure-Kotlin helpers implementing the DNS wire primitives used by dnstt:
 * - RFC 4648 unpadded lowercase Base32 encoding/decoding
 * - DNS query encoding with TXT QTYPE + EDNS0 OPT record (default 1232-byte payload)
 * - DNS TXT RDATA extraction
 * - dnstt:// URI parsing and formatting
 */
object DnsttProtocol {

    private const val BASE32_ALPHABET = "abcdefghijklmnopqrstuvwxyz234567"

    data class ParsedDnsttUri(
        val name: String,
        val domain: String,
        val publicKeyHex: String,
        val resolverEndpoint: String,
        val transport: String,
        val mtu: Int
    )

    data class DnsttProbeOutcome(
        val resolverReachable: Boolean,
        val txtSupported: Boolean,
        val rcode: Int,
        val latencyMs: Long?,
        val nsCount: Int,
        val txtRecordCount: Int,
        val queryHostname: String,
        val summaryFa: String
    )

    fun encodeBase32NoPadding(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val sb = StringBuilder((input.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (b in input) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                bitsLeft -= 5
                val idx = (buffer ushr bitsLeft) and 0x1F
                sb.append(BASE32_ALPHABET[idx])
            }
        }
        if (bitsLeft > 0) {
            val idx = (buffer shl (5 - bitsLeft)) and 0x1F
            sb.append(BASE32_ALPHABET[idx])
        }
        return sb.toString()
    }

    fun decodeBase32NoPadding(input: String): ByteArray {
        val clean = input.trim().lowercase().trimEnd('=')
        if (clean.isEmpty()) return ByteArray(0)
        val out = ByteArrayOutputStream((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in clean) {
            val valIdx = BASE32_ALPHABET.indexOf(ch)
            require(valIdx >= 0) { "Invalid Base32 character: $ch" }
            buffer = (buffer shl 5) or valIdx
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.write((buffer ushr bitsLeft) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    /**
     * Splits an encoded payload string into DNS labels of at most 63 characters each
     * and appends the tunnel NS domain (e.g. `abc123.def456.t.example.com`).
     */
    fun buildTunnelQueryDomain(payload: ByteArray, tunnelDomain: String): String {
        val encoded = encodeBase32NoPadding(payload)
        val cleanDomain = tunnelDomain.trim().trimEnd('.')
        if (encoded.isEmpty()) return cleanDomain
        val labels = encoded.chunked(63)
        return (labels + cleanDomain).joinToString(".")
    }

    /**
     * Builds a real DNS TXT query packet with an EDNS0 OPT pseudo-record advertising
     * UDP payload capacity (`ednsSize`, typically 1232 bytes for dnstt).
     */
    fun buildTxtQueryWithEdns(
        qname: String,
        ednsSize: Int = 1232,
        transactionId: Int = Random.nextInt(1, 0xFFFF)
    ): ByteArray {
        val out = ByteArrayOutputStream(128)
        // Header (12 bytes)
        out.write((transactionId ushr 8) and 0xFF)
        out.write(transactionId and 0xFF)
        out.write(0x01) // RD = 1
        out.write(0x00)
        out.write(0x00); out.write(0x01) // QDCOUNT = 1
        out.write(0x00); out.write(0x00) // ANCOUNT = 0
        out.write(0x00); out.write(0x00) // NSCOUNT = 0
        out.write(0x00); out.write(0x01) // ARCOUNT = 1 (EDNS0 OPT)

        // QNAME
        for (label in qname.trim().trimEnd('.').split('.')) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            val len = bytes.size.coerceAtMost(63)
            if (len > 0) {
                out.write(len)
                out.write(bytes, 0, len)
            }
        }
        out.write(0x00) // root label

        // QTYPE = TXT (16), QCLASS = IN (1)
        out.write(0x00); out.write(DnsPacketCodec.TYPE_TXT)
        out.write(0x00); out.write(0x01)

        // EDNS0 OPT pseudo-record (RFC 6891)
        val clampedSize = ednsSize.coerceIn(512, 1400)
        out.write(0x00) // NAME = root
        out.write(0x00); out.write(0x29) // TYPE = OPT (41)
        out.write((clampedSize ushr 8) and 0xFF)
        out.write(clampedSize and 0xFF)
        out.write(0x00); out.write(0x00); out.write(0x00); out.write(0x00) // TTL / ext RCODE / flags
        out.write(0x00); out.write(0x00) // RDLEN = 0
        return out.toByteArray()
    }

    /**
     * Parses a `dnstt://domain?resolver=...&pubkey=...&mtu=...&name=...` URI.
     */
    fun parseDnsttUri(raw: String): Result<ParsedDnsttUri> = runCatching {
        val line = raw.trim()
        require(line.startsWith("dnstt://", ignoreCase = true)) {
            "لینک باید با dnstt:// شروع شود."
        }
        val uri = java.net.URI(line)
        val domain = (uri.host ?: "").trim().trimEnd('.')
        require(DnsPacketCodec.isValidDomain(domain)) {
            "دامنه داخل لینک معتبر نیست."
        }
        val params = parseQueryParams(uri.rawQuery.orEmpty())
        val pubKey = (params["pubkey"] ?: params["key"] ?: "").trim().lowercase()
        require(DnsPacketCodec.isValidHexPublicKey(pubKey)) {
            "کلید عمومی (pubkey) باید ۶۴ کاراکتر هگز باشد."
        }
        val resolver = (params["resolver"] ?: params["doh"] ?: params["dns"] ?: "https://cloudflare-dns.com/dns-query").trim()
        val transport = when {
            params["transport"]?.equals("UDP", ignoreCase = true) == true -> "UDP"
            resolver.startsWith("https://", ignoreCase = true) -> "DoH"
            else -> "UDP"
        }
        val validResolver = if (transport == "DoH") {
            DnsPacketCodec.isValidDohUrl(resolver)
        } else {
            DnsPacketCodec.isValidIpv4(resolver.substringBefore(':'))
        }
        require(validResolver) {
            "نشانی Resolver داخل لینک معتبر نیست."
        }
        val mtu = params["mtu"]?.toIntOrNull()?.coerceIn(512, 1400) ?: 1232
        val name = params["name"]?.takeIf { it.isNotBlank() } ?: domain
        ParsedDnsttUri(
            name = name,
            domain = domain,
            publicKeyHex = pubKey,
            resolverEndpoint = resolver,
            transport = transport,
            mtu = mtu
        )
    }

    fun formatDnsttUri(
        name: String,
        domain: String,
        publicKeyHex: String,
        resolverEndpoint: String,
        mtu: Int
    ): String {
        val enc = { v: String -> java.net.URLEncoder.encode(v, "UTF-8") }
        return "dnstt://${domain.trim()}?name=${enc(name)}&resolver=${enc(resolverEndpoint)}&pubkey=${publicKeyHex.trim().lowercase()}&mtu=$mtu"
    }

    fun parseMultipleFromText(text: String): List<ParsedDnsttUri> {
        val candidates = mutableListOf<String>()
        val trimmed = text.trim()
        // Support direct plain lines or Base64-encoded subscription bodies
        val decodedBody = if (trimmed.startsWith("dnstt://", ignoreCase = true) || trimmed.contains("dnstt://")) {
            trimmed
        } else {
            runCatching {
                val bytes = android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT)
                String(bytes, Charsets.UTF_8)
            }.getOrDefault(trimmed)
        }
        decodedBody.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("dnstt://", ignoreCase = true) }
            .forEach { candidates.add(it) }

        return candidates.mapNotNull { parseDnsttUri(it).getOrNull() }
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) return@mapNotNull null
            val k = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8").lowercase()
            val v = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
            k to v
        }.toMap()
    }
}
