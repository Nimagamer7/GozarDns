package com.example

import com.example.network.DnsPacketCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsPacketCodecTest {

    @Test
    fun buildAndExtractDnsQuery_roundTripsDomain() {
        val query = DnsPacketCodec.buildDnsQuery("example.com", DnsPacketCodec.TYPE_A, transactionId = 0x1234)
        assertEquals(0x12, query[0].toInt() and 0xFF)
        assertEquals(0x34, query[1].toInt() and 0xFF)
        assertEquals("example.com", DnsPacketCodec.extractQueryDomain(query))
    }

    @Test
    fun parseDnsResponse_extractsFirstIpv4() {
        val query = DnsPacketCodec.buildDnsQuery("a.co", DnsPacketCodec.TYPE_A, transactionId = 0x0042)
        // Build minimal response with 1 A answer -> 93.184.216.34
        val resp = query.toMutableList()
        resp[2] = 0x81.toByte() // QR=1, RD=1
        resp[3] = 0x80.toByte() // RA=1, RCODE=0
        resp[6] = 0x00; resp[7] = 0x01 // ANCOUNT=1
        // Pointer to offset 12 (0xC00C), TYPE=A, CLASS=IN, TTL=60, RDLEN=4, IP=93.184.216.34
        resp.addAll(
            listOf(
                0xC0, 0x0C,
                0x00, 0x01,
                0x00, 0x01,
                0x00, 0x00, 0x00, 0x3C,
                0x00, 0x04,
                93, 184, 216, 34
            ).map { it.toByte() }
        )
        val parsed = DnsPacketCodec.parseDnsResponse(resp.toByteArray())
        assertNotNull(parsed)
        assertTrue(parsed!!.isSuccess)
        assertEquals("93.184.216.34", parsed.firstIpv4)
    }

    @Test
    fun buildIpv4UdpReply_swapsEndpointsAndPreservesPayload() {
        val req = DnsPacketCodec.ParsedUdpPacket(
            version = 4,
            ihlBytes = 20,
            protocol = 17,
            srcIp = byteArrayOf(10, 233.toByte(), 233.toByte(), 1),
            dstIp = byteArrayOf(10, 233.toByte(), 233.toByte(), 2),
            srcPort = 54321,
            dstPort = 53,
            payload = byteArrayOf(1, 2, 3, 4)
        )
        val replyPayload = byteArrayOf(9, 8, 7, 6, 5)
        val replyBytes = DnsPacketCodec.buildIpv4UdpReply(req, replyPayload)
        val parsedReply = DnsPacketCodec.parseIpv4Udp(replyBytes, replyBytes.size)
        assertNotNull(parsedReply)
        assertArrayEquals(req.dstIp, parsedReply!!.srcIp)
        assertArrayEquals(req.srcIp, parsedReply.dstIp)
        assertEquals(53, parsedReply.srcPort)
        assertEquals(54321, parsedReply.dstPort)
        assertArrayEquals(replyPayload, parsedReply.payload)
    }

    @Test
    fun validators_acceptValidAndRejectInvalidInputs() {
        assertTrue(DnsPacketCodec.isValidIpv4("1.1.1.1"))
        assertFalse(DnsPacketCodec.isValidIpv4("999.1.1.1"))
        assertFalse(DnsPacketCodec.isValidIpv4("01.1.1.1"))

        assertTrue(DnsPacketCodec.isValidDohUrl("https://cloudflare-dns.com/dns-query"))
        assertFalse(DnsPacketCodec.isValidDohUrl("http://cloudflare-dns.com/dns-query"))

        assertTrue(DnsPacketCodec.isValidDomain("t.example.com"))
        assertFalse(DnsPacketCodec.isValidDomain("bad domain"))

        assertTrue(DnsPacketCodec.isValidHexPublicKey("a".repeat(64)))
        assertFalse(DnsPacketCodec.isValidHexPublicKey("z".repeat(64)))
        assertFalse(DnsPacketCodec.isValidHexPublicKey("abcd"))

        assertTrue(DnsPacketCodec.isLikelyFilteredOrPrivateIp("10.10.34.35"))
        assertFalse(DnsPacketCodec.isLikelyFilteredOrPrivateIp("93.184.216.34"))
    }
}
