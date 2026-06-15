package io.kstreamer.pipeline

import io.kstreamer.container.ts.TsBuilder
import io.kstreamer.io.HttpDataSource
import io.kstreamer.model.Codec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** In-memory HTTP source: maps URLs to canned bytes. */
private class FakeHttp(private val routes: Map<String, ByteArray>) : HttpDataSource {
    override fun getBytes(url: String): ByteArray =
        routes[url] ?: error("404: $url")
}

class StreamPipelineTest {

    @Test
    fun playsHlsMasterToSamplesEndToEnd() {
        val base = "https://cdn.example.com/live"
        val pmtPid = 0x100
        val esPid = 0x101

        // Each .ts segment = PAT + PMT + one H.264 PES.
        fun segment(pts: Long) = TsBuilder.pat(pmtPid) +
            TsBuilder.pmt(pmtPid, esPid, 0x1B) +
            TsBuilder.pes(esPid, pts, byteArrayOf(0, 0, 0, 1, 0x65, 9))

        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            index.m3u8
        """.trimIndent()
        val media = """
            #EXTM3U
            #EXT-X-TARGETDURATION:2
            #EXT-X-MEDIA-SEQUENCE:0
            #EXTINF:2.0,
            seg0.ts
            #EXTINF:2.0,
            seg1.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val http = FakeHttp(
            mapOf(
                "$base/master.m3u8" to master.toByteArray(),
                "$base/index.m3u8" to media.toByteArray(),
                "$base/seg0.ts" to segment(0),
                "$base/seg1.ts" to segment(180_000), // 2s at 90 kHz
            )
        )

        val sink = CollectingSink()
        StreamPipeline(http).play("$base/master.m3u8", sink)

        assertEquals(1, sink.tracks.size)
        assertEquals(Codec.H264, sink.tracks.single().codec)
        assertEquals(2, sink.samples.size)
        assertEquals(0L, sink.samples[0].ptsUs)
        assertEquals(2_000_000L, sink.samples[1].ptsUs) // 180000 * 1000 / 90
        assertTrue(sink.ended)
    }
}
