package io.kstreamer.pipeline

import io.kstreamer.model.MediaSample
import io.kstreamer.model.Track

/** A [SampleSink] that records everything, for assertions in tests. */
class CollectingSink : SampleSink {
    val tracks = mutableListOf<Track>()
    val samples = mutableListOf<MediaSample>()
    var ended = false
        private set

    override fun onTrack(track: Track) { tracks.add(track) }
    override fun onSample(sample: MediaSample) { samples.add(sample) }
    override fun onEndOfStream() { ended = true }
}
