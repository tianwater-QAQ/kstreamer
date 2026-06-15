package io.kstreamer.hls

import io.kstreamer.io.HttpDataSource
import io.kstreamer.protocol.Container
import io.kstreamer.protocol.MediaSource
import io.kstreamer.protocol.Segment
import io.kstreamer.protocol.StreamProtocol

/** HLS protocol plug-in. Register with `ProtocolRegistry.register(HlsProtocol())`. */
class HlsProtocol(private val maxBandwidth: Int = Int.MAX_VALUE) : StreamProtocol {
    override val id: String = "hls"

    override fun canHandle(url: String): Boolean =
        url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)

    override fun open(url: String, http: HttpDataSource): MediaSource =
        HlsSource(url, http, maxBandwidth)
}

/**
 * Resolves an HLS URL to a flat list of [Segment]s: follows a master playlist to
 * the chosen variant's media playlist (or reads a media playlist directly).
 */
class HlsSource(
    private val url: String,
    private val http: HttpDataSource,
    private val maxBandwidth: Int = Int.MAX_VALUE,
) : MediaSource {

    override val container: Container = Container.MPEG_TS

    private val media: HlsMediaPlaylist by lazy { resolveMediaPlaylist() }

    override val isLive: Boolean get() = media.isLive

    override fun segments(): List<Segment> =
        media.segments.map { Segment(it.url, it.durationUs, it.sequence) }

    private fun resolveMediaPlaylist(): HlsMediaPlaylist {
        val text = http.getText(url)
        if (HlsPlaylistParser.isMaster(text)) {
            val master = HlsPlaylistParser.parseMaster(text, url)
            val variant = master.selectVariant(maxBandwidth)
                ?: error("HLS master playlist has no variants: $url")
            val variantText = http.getText(variant.url)
            return HlsPlaylistParser.parseMedia(variantText, variant.url)
        }
        return HlsPlaylistParser.parseMedia(text, url)
    }
}
