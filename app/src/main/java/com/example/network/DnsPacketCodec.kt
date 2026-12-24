package com.example.network

import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.nio.ByteBuffer
import kotlin.random.Random

/**
 * Pure-Kotlin RFC 1035 DNS wire-format and IPv4/UDP packet codec.
 * Used for both real DNS benchmarking/poisoning probes and VpnService TUN packet forwarding.
 */
object DnsPacketCodec {

    const val TYPE_A = 1
    const val TYPE_NS = 2
    const val TYPE_TXT = 16

    data class ParsedUdpPacket(
        val version: Int,
        val ihlBytes: Int,
        val protocol: Int,
        val srcIp: ByteArray,
        val dstIp: ByteArray,
        val srcPort: Int,
        val dstPort: Int,
        val payload: ByteArray
    )

    data class ParsedDnsResponse(
        val transactionId: Int,
        val rcode: Int,
        val answerCount: Int,
        val firstIpv4: String?,
        val nsCount: Int,
        val txtRecords: List<ByteArray> = emptyList(),
        val rawBytes: ByteArray
    ) {
        val isSuccess: Boolean get() = rcode == 0
    }

    fun buildDnsQuery(
        domain: String,
        queryType: Int = TYPE_A,
        transactionId: Int = Random.nextInt(1, 0xFFFF)
    ): ByteArray {
        val out = ByteArrayOutputStream(64)
        // Header (12 bytes)
        out.write((transactionId ushr 8) and 0xFF)
        out.write(transactionId and 0xFF)
        out.write(0x01) // RD = 1 (recursion desired)
        out.write(0x00)
        out.write(0x00); out.write(0x01) // QDCOUNT = 1
        out.write(0x00); out.write(0x00) // ANCOUNT = 0
        out.write(0x00); out.write(0x00) // NSCOUNT = 0
        out.write(0x00); out.write(0x00) // ARCOUNT = 0

        // QNAME
        val clean = domain.trim().trimEnd('.')
        if (clean.isNotEmpty()) {
            for (label in clean.split('.')) {
                val bytes = label.toByteArray(Charsets.US_ASCII)
                val len = bytes.size.coerceAtMost(63)
                out.write(len)
                out.write(bytes, 0, len)
            }
        }
        out.write(0x00) // root terminator

        // QTYPE & QCLASS (IN = 1)
        out.write((queryType ushr 8) and 0xFF)
        out.write(queryType and 0xFF)
        out.write(0x00); out.write(0x01)
        return out.toByteArray()
    }

    fun parseDnsResponse(data: ByteArray, length: Int = data.size): ParsedDnsResponse? {
        if (length < 12) return null
        val txId = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
        val rcode = data[3].toInt() and 0x0F
        val qdCount = readUInt16(data, 4)
        val anCount = readUInt16(data, 6)
        val nsCount = readUInt16(data, 8)

        var offset = 12
        // Skip questions
        for (i in 0 until qdCount) {
            offset = skipDomainName(data, offset, length) ?: return null
            if (offset + 4 > length) return null
            offset += 4
        }

        var firstIpv4: String? = null
        val txtRecords = mutableListOf<ByteArray>()
        // Parse answers looking for IPv4 A records and TXT records
        for (i in 0 until anCount) {
            offset = skipDomainName(data, offset, length) ?: break
            if (offset + 10 > length) break
            val type = readUInt16(data, offset)
            val rdLength = readUInt16(data, offset + 8)
            offset += 10
            if (offset + rdLength > length) break
            if (type == TYPE_A && rdLength == 4 && firstIpv4 == null) {
                val a = data[offset].toInt() and 0xFF
                val b = data[offset + 1].toInt() and 0xFF
                val c = data[offset + 2].toInt() and 0xFF
                val d = data[offset + 3].toInt() and 0xFF
                firstIpv4 = "$a.$b.$c.$d"
            } else if (type == TYPE_TXT && rdLength > 0) {
                val recordOut = ByteArrayOutputStream(rdLength)
                var txtPos = offset
                val txtEnd = offset + rdLength
                while (txtPos < txtEnd) {
                    val strLen = data[txtPos].toInt() and 0xFF
                    txtPos++
                    if (txtPos + strLen > txtEnd) break
                    recordOut.write(data, txtPos, strLen)
                    txtPos += strLen
                }
                txtRecords.add(recordOut.toByteArray())
            }
            offset += rdLength
        }

        return ParsedDnsResponse(
            transactionId = txId,
            rcode = rcode,
            answerCount = anCount,
            firstIpv4 = firstIpv4,
            nsCount = nsCount,
            txtRecords = txtRecords,
            rawBytes = data.copyOf(length)
        )
    }

    fun extractQueryDomain(data: ByteArray, length: Int = data.size): String {
        if (length < 13) return ""
        val sb = StringBuilder()
        var offset = 12
        var guard = 0
        while (offset < length && guard < 128) {
            val len = data[offset].toInt() and 0xFF
            if (len == 0) break
            if ((len and 0xC0) == 0xC0) break
            offset++
            if (offset + len > length) break
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(data, offset, len, Charsets.US_ASCII))
            offset += len
            guard++
        }
        return sb.toString()
    }

    fun parseIpv4Udp(packet: ByteArray, length: Int): ParsedUdpPacket? {
        if (length < 28) return null
        val version = (packet[0].toInt() and 0xF0) ushr 4
        if (version != 4) return null
        val ihlBytes = (packet[0].toInt() and 0x0F) * 4
        if (ihlBytes < 20 || length < ihlBytes + 8) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val srcPort = readUInt16(packet, ihlBytes)
        val dstPort = readUInt16(packet, ihlBytes + 2)
        val udpLen = readUInt16(packet, ihlBytes + 4)
        val payloadLen = (udpLen - 8).coerceAtLeast(0)
        if (ihlBytes + 8 + payloadLen > length || payloadLen == 0) return null

        val payload = packet.copyOfRange(ihlBytes + 8, ihlBytes + 8 + payloadLen)
        return ParsedUdpPacket(
            version = version,
            ihlBytes = ihlBytes,
            protocol = protocol,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            payload = payload
        )
    }

    /**
     * Builds a valid IPv4 + UDP reply packet reversing source/destination IP & port.
     */
    fun buildIpv4UdpReply(request: ParsedUdpPacket, replyPayload: ByteArray): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + replyPayload.size
        val totalLen = ipHeaderLen + udpLen
        val buf = ByteArray(totalLen)
        val bb = ByteBuffer.wrap(buf)

        // IPv4 header
        bb.put(0x45.toByte()) // version 4, IHL 5
        bb.put(0x00.toByte()) // TOS
        bb.putShort(totalLen.toShort())
        bb.putShort(Random.nextInt(0, 0xFFFF).toShort()) // ID
        bb.putShort(0x4000.toShort()) // Don't fragment
        bb.put(64.toByte()) // TTL
        bb.put(17.toByte()) // UDP
        bb.putShort(0) // checksum placeholder
        bb.put(request.dstIp) // reply src = original dst
        bb.put(request.srcIp) // reply dst = original src

        val ipChecksum = internetChecksum(buf, 0, ipHeaderLen)
        buf[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        buf[11] = (ipChecksum and 0xFF).toByte()

        // UDP header
        bb.putShort(request.dstPort.toShort()) // reply src port
        bb.putShort(request.srcPort.toShort()) // reply dst port
        bb.putShort(udpLen.toShort())
        bb.putShort(0) // checksum placeholder
        bb.put(replyPayload)

        val udpChecksum = udpChecksum(buf, ipHeaderLen, udpLen, request.dstIp, request.srcIp)
        buf[ipHeaderLen + 6] = ((udpChecksum ushr 8) and 0xFF).toByte()
        buf[ipHeaderLen + 7] = (udpChecksum and 0xFF).toByte()
        return buf
    }

    private fun udpChecksum(
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int,
        srcIp: ByteArray,
        dstIp: ByteArray
    ): Int {
        var sum = 0L
        sum += ((srcIp[0].toInt() and 0xFF) shl 8) or (srcIp[1].toInt() and 0xFF)
        sum += ((srcIp[2].toInt() and 0xFF) shl 8) or (srcIp[3].toInt() and 0xFF)
        sum += ((dstIp[0].toInt() and 0xFF) shl 8) or (dstIp[1].toInt() and 0xFF)
        sum += ((dstIp[2].toInt() and 0xFF) shl 8) or (dstIp[3].toInt() and 0xFF)
        sum += 17L // UDP protocol
        sum += udpLen.toLong()

        var i = 0
        while (i + 1 < udpLen) {
            sum += ((packet[udpOffset + i].toInt() and 0xFF) shl 8) or
                (packet[udpOffset + i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < udpLen) {
            sum += (packet[udpOffset + i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        val result = (sum.inv() and 0xFFFFL).toInt()
        return if (result == 0) 0xFFFF else result
    }

    private fun internetChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) {
            sum += (data[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFFL).toInt()
    }

    private fun skipDomainName(data: ByteArray, startOffset: Int, length: Int): Int? {
        var offset = startOffset
        var guard = 0
        while (offset < length && guard < 128) {
            val len = data[offset].toInt() and 0xFF
            if (len == 0) return offset + 1
            if ((len and 0xC0) == 0xC0) {
                return if (offset + 2 <= length) offset + 2 else null
            }
            offset += 1 + len
            guard++
        }
        return null
    }

    private fun readUInt16(data: ByteArray, offset: Int): Int {
        return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
    }

    fun isValidIpv4(ip: String): Boolean {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val n = part.toIntOrNull()
            n != null && n in 0..255 && (part == "0" || !part.startsWith("0"))
        }
    }

    fun isValidDohUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (!trimmed.startsWith("https://")) return false
        return runCatching {
            val uri = java.net.URI(trimmed)
            !uri.host.isNullOrBlank() && uri.scheme == "https"
        }.getOrDefault(false)
    }

    fun isValidDomain(domain: String): Boolean {
        val clean = domain.trim().trimEnd('.')
        if (clean.length !in 3..253 || !clean.contains('.')) return false
        val labelRegex = Regex("^[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?$")
        return clean.split('.').all { labelRegex.matches(it) }
    }

    fun isValidHexPublicKey(hex: String): Boolean {
        val clean = hex.trim()
        return clean.length == 64 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun isLikelyFilteredOrPrivateIp(ip: String): Boolean {
        return runCatching {
            val addr = Inet4Address.getByName(ip)
            val b = addr.address
            val first = b[0].toInt() and 0xFF
            val second = b[1].toInt() and 0xFF
            val third = b[2].toInt() and 0xFF
            // Common sinkhole/filtering range (10.10.34.x) or RFC1918/loopback
            (first == 10 && second == 10 && third == 34) ||
                addr.isLoopbackAddress ||
                addr.isAnyLocalAddress ||
                addr.isSiteLocalAddress
        }.getOrDefault(false)
    }
}
