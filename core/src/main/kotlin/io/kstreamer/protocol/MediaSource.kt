package io.kstreamer.protocol

/** A fetchable chunk of container data (e.g. one `.ts` segment). */
data class Segment(
    val url: String,
    val durationUs: Long,
    val sequence: Long = 0,
)

/**
 * Protocol-agnostic view of a stream: the list of segments to pull, plus the
 * container format they use so the pipeline can pick the right demuxer.
 *
 * For VOD this is the full list; for live, [isLive] is true and the pipeline is
 * expected to re-open the source to discover new segments. (Live refresh is on
 * the roadmap; the 0→1 skeleton handles VOD playlists end-to-end.)
 */
interface MediaSource {
    val container: Container
    val isLive: Boolean
    fun segments(): List<Segment>
}

/** Container format of the segments a [MediaSource] yields. */
enum class Container { MPEG_TS, FMP4, UNKNOWN }
