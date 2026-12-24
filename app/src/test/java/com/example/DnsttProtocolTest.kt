package com.example

import com.example.network.DnsPacketCodec
import com.example.network.DnsttProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsttProtocolTest {

    @Test
    fun base32NoPadding_roundTripsArbitraryBytes() {
        val sample = byteArrayOf(0x00, 0x01, 0x7F, 0x80.toByte(), 0xFE.toByte(), 0xFF.toByte(), 0x42, 0x9A.toByte())
        val encoded = DnsttProtocol.encodeBase32NoPadding(sample)
        assertTrue(encoded.all { it in 'a'..'z' || it in '2'..'7' })
        assertArrayEquals(sample, DnsttProtocol.decodeBase32NoPadding(encoded))
    }

    @Test
    fun buildTunnelQueryDomain_splitsLongLabelsUnder64Bytes() {
        val payload = ByteArray(100) { (it * 7 + 3).toByte() }
        val qname = DnsttProtocol.buildTunnelQueryDomain(payload, "t.example.com")
        assertTrue(qname.endsWith(".t.example.com"))
        qname.split('.').forEach { label ->
            assertTrue("Label exceeds 63 chars: $label", label.length in 1..63)
        }
    }

    @Test
    fun buildTxtQueryWithEdns_encodesTxtAndOptRecord() {
        val packet = DnsttProtocol.buildTxtQueryWithEdns("abc.t.example.com", ednsSize = 1232, transactionId = 0x5678)
        assertEquals(0x56, packet[0].toInt() and 0xFF)
        assertEquals(0x78, packet[1].toInt() and 0xFF)
        assertEquals(1, ((packet[10].toInt() and 0xFF) shl 8) or (packet[11].toInt() and 0xFF)) // ARCOUNT=1
        assertEquals("abc.t.example.com", DnsPacketCodec.extractQueryDomain(packet))
    }

    @Test
    fun parseDnsResponse_extractsTxtRdata() {
        val query = DnsPacketCodec.buildDnsQuery("a.co", DnsPacketCodec.TYPE_TXT, transactionId = 0x0011)
        val resp = query.toMutableList()
        resp[2] = 0x81.toByte()
        resp[3] = 0x80.toByte()
        resp[6] = 0x00; resp[7] = 0x01 // ANCOUNT=1
        val txtPayload = "hello-dnstt".toByteArray(Charsets.US_ASCII)
        val rdataLen = 1 + txtPayload.size
        resp.addAll(
            listOf(
                0xC0.toByte(), 0x0C.toByte(),
                0x00, 0x10, // TXT
                0x00, 0x01, // IN
                0x00, 0x00, 0x00, 0x3C, // TTL
                ((rdataLen ushr 8) and 0xFF).toByte(), (rdataLen and 0xFF).toByte(),
                txtPayload.size.toByte()
            )
        )
        resp.addAll(txtPayload.toList())
        val parsed = DnsPacketCodec.parseDnsResponse(resp.toByteArray())
        assertNotNull(parsed)
        assertEquals(1, parsed!!.txtRecords.size)
        assertEquals("hello-dnstt", String(parsed.txtRecords.first(), Charsets.US_ASCII))
    }

    @Test
    fun parseAndFormatDnsttUri_roundTripsFields() {
        val pubKey = "0123456789abcdef".repeat(4)
        val uri = DnsttProtocol.formatDnsttUri(
            name = "DE-Node",
            domain = "t.example.com",
            publicKeyHex = pubKey,
            resolverEndpoint = "https://cloudflare-dns.com/dns-query",
            mtu = 1232
        )
        val parsed = DnsttProtocol.parseDnsttUri(uri).getOrThrow()
        assertEquals("DE-Node", parsed.name)
        assertEquals("t.example.com", parsed.domain)
        assertEquals(pubKey, parsed.publicKeyHex)
        assertEquals("DoH", parsed.transport)
        assertEquals(1232, parsed.mtu)
    }
}
