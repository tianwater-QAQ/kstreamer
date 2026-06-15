package io.kstreamer.android

import android.media.MediaCodec
import android.media.MediaFormat
import android.view.Surface
import io.kstreamer.model.Codec
import io.kstreamer.model.MediaSample
import io.kstreamer.model.Track
import io.kstreamer.model.TrackType
import io.kstreamer.pipeline.SampleSink

/**
 * A [SampleSink] that decodes the core's video samples with a hardware
 * [MediaCodec] and renders frames to a [Surface]. This is the on-device half of
 * the SDK — the pure core hands it tracks and samples, it does the GPU work.
 *
 * Skeleton scope: H.264/H.265 video to a Surface. Audio (AudioTrack), A/V sync
 * and dynamic resolution from SPS are on the roadmap — see README.
 */
class MediaCodecVideoDecoder(private val surface: Surface) : SampleSink {

    private var codec: MediaCodec? = null
    private val bufferInfo = MediaCodec.BufferInfo()

    override fun onTrack(track: Track) {
        if (track.type != TrackType.VIDEO || codec != null) return
        val mime = when (track.codec) {
            Codec.H264 -> MediaFormat.MIMETYPE_VIDEO_AVC
            Codec.H265 -> MediaFormat.MIMETYPE_VIDEO_HEVC
            else -> return
        }
        // Initial size is a hint; MediaCodec adapts once it parses the SPS.
        val format = MediaFormat.createVideoFormat(mime, 1920, 1080)
        codec = MediaCodec.createDecoderByType(mime).apply {
            configure(format, surface, null, 0)
            start()
        }
    }

    override fun onSample(sample: MediaSample) {
        val c = codec ?: return
        if (sample.type != TrackType.VIDEO) return

        val inIndex = c.dequeueInputBuffer(TIMEOUT_US)
        if (inIndex >= 0) {
            c.getInputBuffer(inIndex)?.apply {
                clear()
                put(sample.data)
            }
            val pts = if (sample.ptsUs == MediaSample.NO_TIMESTAMP) 0L else sample.ptsUs
            c.queueInputBuffer(inIndex, 0, sample.size, pts, 0)
        }
        drainOutput(c, render = true)
    }

    override fun onEndOfStream() {
        val c = codec ?: return
        val inIndex = c.dequeueInputBuffer(TIMEOUT_US)
        if (inIndex >= 0) {
            c.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
        }
        drainOutput(c, render = true)
        try {
            c.stop()
        } finally {
            c.release()
            codec = null
        }
    }

    private fun drainOutput(c: MediaCodec, render: Boolean) {
        var index = c.dequeueOutputBuffer(bufferInfo, 0)
        while (index >= 0) {
            // releaseOutputBuffer(render=true) hands the frame to the Surface.
            c.releaseOutputBuffer(index, render)
            if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            index = c.dequeueOutputBuffer(bufferInfo, 0)
        }
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
    }
}
