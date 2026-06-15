package io.kstreamer.container.ts

import io.kstreamer.model.Codec
import io.kstreamer.model.TrackType
import io.kstreamer.pipeline.CollectingSink
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TsDemuxerTest {
    private val pmtPid = 0x100
    private val esPid = 0x101

    @Test
    fun discoversH264TrackFromPatPmt() {
        val sink = CollectingSink()
        val demuxer = TsDemuxer()
        demuxer.feed(TsBuilder.pat(pmtPid), sink)
        demuxer.feed(TsBuilder.pmt(pmtPid, esPid, streamType = 0x1B), sink)

        assertEquals(1, sink.tracks.size)
        val track = sink.tracks.single()
        assertEquals(esPid, track.id)
        assertEquals(TrackType.VIDEO, track.type)
        assertEquals(Codec.H264, track.codec)
    }

    @Test
    fun extractsPesSampleWithPtsAndPayload() {
        val sink = CollectingSink()
        val demuxer = TsDemuxer()
        val es = byteArrayOf(0, 0, 0, 1, 0x65, 11, 22, 33)
        val pts90k = 900_000L // 10s at 90 kHz

        demuxer.feed(TsBuilder.pat(pmtPid), sink)
        demuxer.feed(TsBuilder.pmt(pmtPid, esPid, 0x1B), sink)
        demuxer.feed(TsBuilder.pes(esPid, pts90k, es), sink)
        demuxer.flush(sink) // the only PES is finalized on flush

        assertEquals(1, sink.samples.size)
        val sample = sink.samples.single()
        assertEquals(esPid, sample.trackId)
        assertEquals(TrackType.VIDEO, sample.type)
        assertEquals(10_000_000L, sample.ptsUs) // 900000 * 1000 / 90
        assertTrue(sample.isKeyFrame)
        assertContentEquals(es, sample.data)
    }

    @Test
    fun resyncsOnGarbageBetweenPackets() {
        val sink = CollectingSink()
        val demuxer = TsDemuxer()
        // prepend a stray byte; demuxer should resync to the 0x47 sync byte
        val withGarbage = byteArrayOf(0x00) + TsBuilder.pat(pmtPid) +
            TsBuilder.pmt(pmtPid, esPid, 0x1B)
        demuxer.feed(withGarbage, sink)
        assertEquals(1, sink.tracks.size)
    }
}
