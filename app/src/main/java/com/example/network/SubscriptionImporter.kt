package com.example.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches HTTPS subscription URLs containing `dnstt://` links (plain or Base64-encoded).
 */
class SubscriptionImporter {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4000, TimeUnit.MILLISECONDS)
        .readTimeout(6000, TimeUnit.MILLISECONDS)
        .callTimeout(8000, TimeUnit.MILLISECONDS)
        .build()

    suspend fun fetchFromUrl(url: String): Result<List<DnsttProtocol.ParsedDnsttUri>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = url.trim()
                require(trimmed.startsWith("https://", ignoreCase = true)) {
                    "آدرس اشتراک باید با https:// شروع شود."
                }
                val uri = java.net.URI(trimmed)
                require(!uri.host.isNullOrBlank()) {
                    "آدرس اشتراک معتبر نیست."
                }
                val req = Request.Builder()
                    .url(trimmed)
                    .get()
                    .header("Cache-Control", "no-cache")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("خطای سرور اشتراک: HTTP ${resp.code}")
                    }
                    val body = resp.body ?: error("پاسخ خالی از لینک اشتراک")
                    val bytes = body.byteStream().use { stream ->
                        val maxBytes = 256 * 1024 // 256 KB safety cap
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val n = stream.read(chunk)
                            if (n <= 0) break
                            total += n
                            require(total <= maxBytes) { "حجم فایل اشتراک بیش از حد مجاز است." }
                            buffer.write(chunk, 0, n)
                        }
                        buffer.toByteArray()
                    }
                    val parsed = DnsttProtocol.parseMultipleFromText(String(bytes, Charsets.UTF_8))
                    require(parsed.isNotEmpty()) {
                        "هیچ لینک dnstt:// معتبری در این اشتراک پیدا نشد."
                    }
                    parsed
                }
            }
        }
}
