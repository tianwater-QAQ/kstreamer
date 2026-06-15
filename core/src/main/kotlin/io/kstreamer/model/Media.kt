package io.kstreamer.model

/** Kind of elementary stream carried by a track. */
enum class TrackType { VIDEO, AUDIO, OTHER }

/** Codecs kstreamer's demuxers can identify. Decoding happens in the Android layer. */
enum class Codec { H264, H265, AAC, MP3, UNKNOWN }

/** A single elementary stream discovered while demuxing. */
data class Track(
    val id: Int,
    val type: TrackType,
    val codec: Codec,
)

/**
 * One unit of coded media (an access unit / PES payload) ready to be handed to a
 * decoder. [data] is owned by the receiver; [ptsUs] is the presentation timestamp
 * in microseconds, or [NO_TIMESTAMP] if unknown.
 */
class MediaSample(
    val trackId: Int,
    val type: TrackType,
    val data: ByteArray,
    val ptsUs: Long = NO_TIMESTAMP,
    val isKeyFrame: Boolean = false,
) {
    val size: Int get() = data.size

    companion object {
        const val NO_TIMESTAMP: Long = Long.MIN_VALUE
    }
}
