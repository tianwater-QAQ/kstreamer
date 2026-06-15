package io.kstreamer.pipeline

/**
 * Splits a container byte stream into elementary-stream samples, pushing tracks
 * and samples to a [SampleSink]. Implementations: [io.kstreamer.container.ts.TsDemuxer]
 * (MPEG-TS); fMP4 is on the roadmap.
 */
interface Demuxer {
    /** Feed one segment's bytes. May be called repeatedly for successive segments. */
    fun feed(data: ByteArray, sink: SampleSink)

    /** Flush any buffered (incomplete) access unit to the sink. */
    fun flush(sink: SampleSink) {}
}
