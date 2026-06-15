package io.kstreamer.pipeline

import io.kstreamer.container.ts.TsDemuxer
import io.kstreamer.hls.HlsProtocol
import io.kstreamer.io.HttpDataSource
import io.kstreamer.protocol.Container
import io.kstreamer.protocol.StreamProtocol

/**
 * The end-to-end 0→1 path, all in pure Kotlin: open a URL with a [StreamProtocol]
 * → list its segments → pull each segment over [HttpDataSource] → demux into
 * samples → push to a [SampleSink] ("the decoder").
 *
 * On Android the sink is a MediaCodec-backed decoder; in tests it's a list
 * collector. Either way this orchestration is identical and testable off-device.
 */
class StreamPipeline(
    private val http: HttpDataSource,
    private val protocol: StreamProtocol = HlsProtocol(),
) {
    /**
     * Play [url] into [sink]. [maxSegments] bounds how many segments are pulled
     * (useful for VOD tests and for a quick warm-up); defaults to the whole list.
     */
    fun play(url: String, sink: SampleSink, maxSegments: Int = Int.MAX_VALUE) {
        val source = protocol.open(url, http)
        val demuxer = when (source.container) {
            Container.MPEG_TS -> TsDemuxer()
            else -> error("Unsupported container: ${source.container}")
        }
        for (segment in source.segments().take(maxSegments)) {
            demuxer.feed(http.getBytes(segment.url), sink)
        }
        demuxer.flush(sink)
        sink.onEndOfStream()
    }
}
