package io.kstreamer.container.ts

import io.kstreamer.model.Codec
import io.kstreamer.model.MediaSample
import io.kstreamer.model.Track
import io.kstreamer.model.TrackType
import io.kstreamer.pipeline.Demuxer
import io.kstreamer.pipeline.SampleSink

/**
 * A focused MPEG-TS (188-byte packet) demuxer: reads PAT → PMT to discover the
 * elementary streams, then reassembles PES packets per PID and emits one
 * [MediaSample] per access unit with its PTS (90 kHz → microseconds).
 *
 * Scope (the 0→1 skeleton): single-packet PAT/PMT sections, the first program,
 * and the common video/audio stream types. Multi-packet PSI, scrambling and
 * splice points are tracked on the roadmap. Pure logic, fully unit-tested.
 */
class TsDemuxer : Demuxer {
    private companion object {
        const val PACKET_SIZE = 188
        const val SYNC: Int = 0x47
        const val PAT_PID = 0x00
    }

    private var pmtPid = -1
    private val tracks = HashMap<Int, Track>()         // PID -> Track
    private val emitted = HashSet<Int>()               // tracks announced to sink
    private val pending = HashMap<Int, MutableList<Byte>>()  // PID -> buffered PES bytes

    override fun feed(data: ByteArray, sink: SampleSink) {
        var off = 0
        while (off + PACKET_SIZE <= data.size) {
            if (data[off].toInt() and 0xFF == SYNC) {
                handlePacket(data, off, sink)
                off += PACKET_SIZE
            } else {
                off++ // resync
            }
        }
    }

    override fun flush(sink: SampleSink) {
        for ((pid, buf) in pending) finishPes(pid, buf, sink)
        pending.clear()
    }

    private fun handlePacket(d: ByteArray, base: Int, sink: SampleSink) {
        val b1 = d[base + 1].toInt() and 0xFF
        val b2 = d[base + 2].toInt() and 0xFF
        val b3 = d[base + 3].toInt() and 0xFF
        val payloadStart = b1 and 0x40 != 0          // payload_unit_start_indicator
        val pid = ((b1 and 0x1F) shl 8) or b2
        val adaptation = (b3 shr 4) and 0x03
        if (adaptation == 0x00 || adaptation == 0x02) return // no payload

        var p = base + 4
        if (adaptation == 0x03) {
            val afLen = d[p].toInt() and 0xFF
            p += 1 + afLen
        }
        if (p >= base + PACKET_SIZE) return

        when (pid) {
            PAT_PID -> if (payloadStart) parsePat(d, p)
            pmtPid -> if (payloadStart) parsePmt(d, p, sink)
            in tracks.keys -> handleEs(pid, d, p, base + PACKET_SIZE, payloadStart, sink)
        }
    }

    private fun sectionStart(d: ByteArray, p: Int): Int {
        val pointer = d[p].toInt() and 0xFF      // pointer_field
        return p + 1 + pointer
    }

    private fun parsePat(d: ByteArray, p: Int) {
        var s = sectionStart(d, p)
        // table_id(1) section_length(2) tsid(2) ver(1) secno(1) last(1)
        val sectionLength = ((d[s + 1].toInt() and 0x0F) shl 8) or (d[s + 2].toInt() and 0xFF)
        val end = s + 3 + sectionLength - 4 // minus CRC32
        var i = s + 8
        while (i + 4 <= end) {
            val program = ((d[i].toInt() and 0xFF) shl 8) or (d[i + 1].toInt() and 0xFF)
            val pid = ((d[i + 2].toInt() and 0x1F) shl 8) or (d[i + 3].toInt() and 0xFF)
            if (program != 0) { pmtPid = pid; break }  // first real program
            i += 4
        }
    }

    private fun parsePmt(d: ByteArray, p: Int, sink: SampleSink) {
        val s = sectionStart(d, p)
        val sectionLength = ((d[s + 1].toInt() and 0x0F) shl 8) or (d[s + 2].toInt() and 0xFF)
        val end = s + 3 + sectionLength - 4
        val programInfoLength = ((d[s + 10].toInt() and 0x0F) shl 8) or (d[s + 11].toInt() and 0xFF)
        var i = s + 12 + programInfoLength
        while (i + 5 <= end) {
            val streamType = d[i].toInt() and 0xFF
            val esPid = ((d[i + 1].toInt() and 0x1F) shl 8) or (d[i + 2].toInt() and 0xFF)
            val esInfoLength = ((d[i + 3].toInt() and 0x0F) shl 8) or (d[i + 4].toInt() and 0xFF)
            val (type, codec) = mapStreamType(streamType)
            if (codec != Codec.UNKNOWN && !tracks.containsKey(esPid)) {
                tracks[esPid] = Track(esPid, type, codec)
            }
            i += 5 + esInfoLength
        }
        // Announce tracks once known.
        for ((pid, track) in tracks) if (emitted.add(pid)) sink.onTrack(track)
    }

    private fun handleEs(pid: Int, d: ByteArray, from: Int, to: Int, payloadStart: Boolean, sink: SampleSink) {
        if (payloadStart) {
            pending.remove(pid)?.let { finishPes(pid, it, sink) }
            val buf = ArrayList<Byte>(to - from)
            for (k in from until to) buf.add(d[k])
            pending[pid] = buf
        } else {
            val buf = pending[pid] ?: return
            for (k in from until to) buf.add(d[k])
        }
    }

    private fun finishPes(pid: Int, buf: List<Byte>, sink: SampleSink) {
        val track = tracks[pid] ?: return
        val bytes = ByteArray(buf.size) { buf[it] }
        if (bytes.size < 9) return
        // PES start code 0x000001
        if (bytes[0].toInt() and 0xFF != 0x00 || bytes[1].toInt() and 0xFF != 0x00 ||
            bytes[2].toInt() and 0xFF != 0x01
        ) return
        val ptsDtsFlags = (bytes[7].toInt() and 0xFF) shr 6
        val pesHeaderDataLen = bytes[8].toInt() and 0xFF
        var pts = MediaSample.NO_TIMESTAMP
        if (ptsDtsFlags and 0x2 != 0 && bytes.size >= 14) {
            pts = readPts(bytes, 9)
        }
        val esStart = 9 + pesHeaderDataLen
        if (esStart > bytes.size) return
        val es = bytes.copyOfRange(esStart, bytes.size)
        val ptsUs = if (pts == MediaSample.NO_TIMESTAMP) pts else pts * 1000 / 90
        sink.onSample(MediaSample(pid, track.type, es, ptsUs, isKeyFrame = track.type == TrackType.VIDEO))
    }

    /** Decode a 33-bit PTS from the 5-byte timestamp field starting at [o]. */
    private fun readPts(b: ByteArray, o: Int): Long {
        val b0 = b[o].toInt() and 0xFF
        val b1 = b[o + 1].toInt() and 0xFF
        val b2 = b[o + 2].toInt() and 0xFF
        val b3 = b[o + 3].toInt() and 0xFF
        val b4 = b[o + 4].toInt() and 0xFF
        return ((b0 shr 1 and 0x07).toLong() shl 30) or
            (b1.toLong() shl 22) or
            ((b2 shr 1 and 0x7F).toLong() shl 15) or
            (b3.toLong() shl 7) or
            (b4 shr 1 and 0x7F).toLong()
    }

    private fun mapStreamType(streamType: Int): Pair<TrackType, Codec> = when (streamType) {
        0x1B -> TrackType.VIDEO to Codec.H264
        0x24 -> TrackType.VIDEO to Codec.H265
        0x0F -> TrackType.AUDIO to Codec.AAC
        0x03, 0x04 -> TrackType.AUDIO to Codec.MP3
        else -> TrackType.OTHER to Codec.UNKNOWN
    }
}
