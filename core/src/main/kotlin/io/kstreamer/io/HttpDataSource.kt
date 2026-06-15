package io.kstreamer.io

/**
 * Minimal HTTP abstraction so the pure-Kotlin core never depends on a concrete
 * HTTP client. Production code plugs in OkHttp (or `HttpURLConnection`); tests
 * plug in an in-memory fake. This keeps protocol parsing and demuxing fully
 * unit-testable off-device.
 */
interface HttpDataSource {
    /** Fetch [url] as raw bytes (e.g. a media segment). */
    fun getBytes(url: String): ByteArray

    /** Fetch [url] as UTF-8 text (e.g. an HLS playlist). */
    fun getText(url: String): String = String(getBytes(url), Charsets.UTF_8)
}
