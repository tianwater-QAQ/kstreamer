package io.kstreamer.android

import android.view.Surface
import io.kstreamer.hls.HlsProtocol
import io.kstreamer.io.HttpDataSource
import io.kstreamer.pipeline.StreamPipeline

/**
 * High-level entry point: give it a stream URL and a [Surface], and it pulls,
 * demuxes (in the pure core) and decodes (via [MediaCodecVideoDecoder]) on a
 * background thread.
 *
 * ```kotlin
 * val player = KStreamerPlayer()
 * player.play("https://example.com/live/master.m3u8", surfaceView.holder.surface)
 * // ...
 * player.stop()
 * ```
 */
class KStreamerPlayer(
    private val http: HttpDataSource = UrlHttpDataSource(),
) {
    private var worker: Thread? = null

    fun play(url: String, surface: Surface) {
        stop()
        val sink = MediaCodecVideoDecoder(surface)
        val pipeline = StreamPipeline(http, HlsProtocol())
        worker = Thread({
            try {
                pipeline.play(url, sink)
            } catch (_: InterruptedException) {
                // stopped
            } catch (e: Exception) {
                android.util.Log.e("KStreamer", "playback failed", e)
            }
        }, "kstreamer-pipeline").apply { start() }
    }

    fun stop() {
        worker?.interrupt()
        worker = null
    }
}
