package io.kstreamer.pipeline

import io.kstreamer.model.MediaSample
import io.kstreamer.model.Track

/**
 * The consumer of demuxed media — i.e. "the decoder". The pure core emits
 * [Track]s and [MediaSample]s to this interface; the Android layer implements it
 * by feeding MediaCodec and rendering to a Surface. A test implements it by
 * collecting samples into a list. This is the seam between off-device logic and
 * on-device decoding.
 */
interface SampleSink {
    /** Called once per discovered elementary stream before its first sample. */
    fun onTrack(track: Track)

    /** Called for each coded access unit, in decode order. */
    fun onSample(sample: MediaSample)

    /** Called when the stream ends (VOD) — no more samples will arrive. */
    fun onEndOfStream() {}
}
