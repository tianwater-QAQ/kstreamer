package io.kstreamer.protocol

import io.kstreamer.io.HttpDataSource

/**
 * A streaming protocol plug-in (HLS today; RTMP / DASH / SRT later).
 *
 * Implementations turn a URL into a [MediaSource] that can list the media
 * segments to fetch. New protocols are added by implementing this interface and
 * registering it with [ProtocolRegistry] — nothing else in the pipeline changes.
 */
interface StreamProtocol {
    /** Human-readable protocol id, e.g. `"hls"`. */
    val id: String

    /** True if this protocol can handle [url] (by extension / scheme / content). */
    fun canHandle(url: String): Boolean

    /** Open [url] and return a source describing its segments. */
    fun open(url: String, http: HttpDataSource): MediaSource
}
