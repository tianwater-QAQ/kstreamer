package io.kstreamer.android

import io.kstreamer.io.HttpDataSource
import java.net.HttpURLConnection
import java.net.URL

/**
 * Concrete [HttpDataSource] backed by [HttpURLConnection] — no third-party
 * dependency. Swap in OkHttp by implementing the same interface if you want
 * connection pooling / HTTP/2. The pure core does not care which one you use.
 */
class UrlHttpDataSource(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 15_000,
) : HttpDataSource {

    override fun getBytes(url: String): ByteArray {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            requestMethod = "GET"
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code for $url")
            return conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }
}
