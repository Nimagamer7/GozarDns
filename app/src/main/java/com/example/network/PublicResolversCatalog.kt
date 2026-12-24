package com.example.network

/**
 * Curated catalog of well-known public recursive DNS resolvers (UDP/53 and DoH)
 * used by the TXT/EDNS0 tunneling readiness scanner.
 */
object PublicResolversCatalog {

    data class ResolverCandidate(
        val label: String,
        val endpoint: String,
        val regionTag: String
    )

    val all: List<ResolverCandidate> = listOf(
        // Global anycast UDP/53
        ResolverCandidate("Cloudflare Primary", "1.1.1.1", "بین‌المللی"),
        ResolverCandidate("Cloudflare Secondary", "1.0.0.1", "بین‌المللی"),
        ResolverCandidate("Google Primary", "8.8.8.8", "بین‌المللی"),
        ResolverCandidate("Google Secondary", "8.8.4.4", "بین‌المللی"),
        ResolverCandidate("Quad9 Primary", "9.9.9.9", "بین‌المللی"),
        ResolverCandidate("Quad9 Secondary", "149.112.112.112", "بین‌المللی"),
        ResolverCandidate("OpenDNS Primary", "208.67.222.222", "بین‌المللی"),
        ResolverCandidate("OpenDNS Secondary", "208.67.220.220", "بین‌المللی"),
        ResolverCandidate("AdGuard Default", "94.140.14.14", "بین‌المللی"),
        ResolverCandidate("AdGuard Secondary", "94.140.15.15", "بین‌المللی"),
        ResolverCandidate("CleanBrowsing Security", "185.228.168.9", "بین‌المللی"),
        ResolverCandidate("Control D Free", "76.76.2.0", "بین‌المللی"),
        ResolverCandidate("DNS.SB Primary", "185.222.222.222", "بین‌المللی"),
        ResolverCandidate("DNS.SB Secondary", "45.11.45.11", "بین‌المللی"),
        ResolverCandidate("Verisign Primary", "64.6.64.6", "بین‌المللی"),
        ResolverCandidate("Verisign Secondary", "64.6.65.6", "بین‌المللی"),
        // Domestic / anti-sanction UDP/53
        ResolverCandidate("شکن (Shecan)", "178.22.122.100", "داخلی"),
        ResolverCandidate("الکترو (Electro)", "78.157.42.100", "داخلی"),
        ResolverCandidate("۴۰۳ آنلاین", "10.202.10.202", "داخلی"),
        ResolverCandidate("بگذر (Begzar)", "185.55.226.26", "داخلی"),
        // Public DoH endpoints
        ResolverCandidate("Cloudflare DoH", "https://cloudflare-dns.com/dns-query", "DoH"),
        ResolverCandidate("Google DoH", "https://dns.google/dns-query", "DoH"),
        ResolverCandidate("Quad9 DoH", "https://dns.quad9.net/dns-query", "DoH"),
        ResolverCandidate("AdGuard DoH", "https://dns.adguard-dns.com/dns-query", "DoH"),
        ResolverCandidate("Mullvad DoH", "https://dns.mullvad.net/dns-query", "DoH"),
        ResolverCandidate("LibreDNS DoH", "https://doh.libredns.gr/dns-query", "DoH"),
        ResolverCandidate("DNS.SB DoH", "https://doh.dns.sb/dns-query", "DoH"),
        ResolverCandidate("شکن DoH", "https://free.shecan.ir/dns-query", "DoH")
    )
}
