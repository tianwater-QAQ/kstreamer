package io.kstreamer.hls

/** A rendition listed in a master playlist (`#EXT-X-STREAM-INF`). */
data class HlsVariant(
    val url: String,
    val bandwidth: Int,
    val resolution: String? = null,
    val codecs: String? = null,
)

/** Master (multivariant) playlist: a set of [variants] at different bitrates. */
data class HlsMasterPlaylist(
    val variants: List<HlsVariant>,
) {
    /** Pick the highest-bandwidth variant at or below [maxBandwidth] (or the lowest). */
    fun selectVariant(maxBandwidth: Int = Int.MAX_VALUE): HlsVariant? {
        if (variants.isEmpty()) return null
        val eligible = variants.filter { it.bandwidth <= maxBandwidth }
        return (eligible.ifEmpty { variants }).maxByOrNull { it.bandwidth }
    }
}

/** One media segment in a media playlist (`#EXTINF` + URI). */
data class HlsSegment(
    val url: String,
    val durationUs: Long,
    val sequence: Long,
)

/** Media playlist: the actual list of [segments] for one rendition. */
data class HlsMediaPlaylist(
    val targetDurationSec: Int,
    val mediaSequence: Long,
    val isLive: Boolean,
    val segments: List<HlsSegment>,
)
