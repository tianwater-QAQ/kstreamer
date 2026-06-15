package io.kstreamer.hls

import io.kstreamer.io.Urls

/**
 * Parser for HLS playlists (RFC 8216). Pure text in, data classes out — no I/O,
 * so it is trivially unit-testable. Handles the tags the 0→1 pipeline needs:
 * master: `#EXT-X-STREAM-INF`; media: `#EXT-X-TARGETDURATION`,
 * `#EXT-X-MEDIA-SEQUENCE`, `#EXTINF`, `#EXT-X-ENDLIST`. Relative segment/variant
 * URIs are resolved against [baseUrl].
 */
object HlsPlaylistParser {

    fun isMaster(text: String): Boolean = text.contains("#EXT-X-STREAM-INF")

    fun parseMaster(text: String, baseUrl: String = ""): HlsMasterPlaylist {
        val variants = mutableListOf<HlsVariant>()
        val lines = text.lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.startsWith("#EXT-X-STREAM-INF:")) {
                val attrs = parseAttributes(line.substringAfter(':'))
                // The URI is on the next non-comment, non-blank line.
                var j = i + 1
                while (j < lines.size && (lines[j].isBlank() || lines[j].trim().startsWith("#"))) j++
                if (j < lines.size) {
                    val uri = lines[j].trim()
                    variants.add(
                        HlsVariant(
                            url = Urls.resolve(baseUrl, uri),
                            bandwidth = attrs["BANDWIDTH"]?.toIntOrNull() ?: 0,
                            resolution = attrs["RESOLUTION"],
                            codecs = attrs["CODECS"]?.trim('"'),
                        )
                    )
                    i = j
                }
            }
            i++
        }
        return HlsMasterPlaylist(variants)
    }

    fun parseMedia(text: String, baseUrl: String = ""): HlsMediaPlaylist {
        var targetDuration = 0
        var mediaSequence = 0L
        var hasEndList = false
        var pendingDurationUs = 0L
        val segments = mutableListOf<HlsSegment>()
        var seq = -1L

        for (raw in text.lines()) {
            val line = raw.trim()
            when {
                line.isEmpty() -> {}
                line.startsWith("#EXT-X-TARGETDURATION:") ->
                    targetDuration = line.substringAfter(':').toIntOrNull() ?: 0
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> {
                    mediaSequence = line.substringAfter(':').toLongOrNull() ?: 0
                    seq = mediaSequence - 1
                }
                line.startsWith("#EXT-X-ENDLIST") -> hasEndList = true
                line.startsWith("#EXTINF:") -> {
                    val durStr = line.substringAfter(':').substringBefore(',').trim()
                    pendingDurationUs = ((durStr.toDoubleOrNull() ?: 0.0) * 1_000_000).toLong()
                }
                line.startsWith("#") -> {} // ignore other tags for now
                else -> {
                    if (seq < 0) seq = mediaSequence - 1
                    seq++
                    segments.add(
                        HlsSegment(
                            url = Urls.resolve(baseUrl, line),
                            durationUs = pendingDurationUs,
                            sequence = seq,
                        )
                    )
                    pendingDurationUs = 0L
                }
            }
        }
        return HlsMediaPlaylist(
            targetDurationSec = targetDuration,
            mediaSequence = mediaSequence,
            isLive = !hasEndList,
            segments = segments,
        )
    }

    /** Parse a comma-separated attribute list, respecting quoted values. */
    internal fun parseAttributes(s: String): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        var i = 0
        val n = s.length
        while (i < n) {
            val eq = s.indexOf('=', i)
            if (eq < 0) break
            val key = s.substring(i, eq).trim()
            var j = eq + 1
            val value: String
            if (j < n && s[j] == '"') {
                val end = s.indexOf('"', j + 1)
                value = if (end < 0) s.substring(j + 1) else s.substring(j + 1, end)
                j = if (end < 0) n else end + 1
            } else {
                var k = j
                while (k < n && s[k] != ',') k++
                value = s.substring(j, k).trim()
                j = k
            }
            map[key] = value
            // skip trailing comma
            while (j < n && (s[j] == ',' || s[j] == ' ')) j++
            i = j
        }
        return map
    }
}
