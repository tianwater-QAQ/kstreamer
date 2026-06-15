package io.kstreamer.hls

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HlsPlaylistParserTest {

    @Test
    fun parsesMasterVariantsAndResolvesUrls() {
        val text = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=1280000,RESOLUTION=1280x720,CODECS="avc1.4d401f,mp4a.40.2"
            720p.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=400000,RESOLUTION=416x234
            240p.m3u8
        """.trimIndent()

        val master = HlsPlaylistParser.parseMaster(text, "https://cdn.example.com/live/master.m3u8")
        assertEquals(2, master.variants.size)
        val hi = master.variants[0]
        assertEquals(1_280_000, hi.bandwidth)
        assertEquals("1280x720", hi.resolution)
        assertEquals("avc1.4d401f,mp4a.40.2", hi.codecs)
        assertEquals("https://cdn.example.com/live/720p.m3u8", hi.url)

        assertEquals(1_280_000, master.selectVariant()!!.bandwidth)
        assertEquals(400_000, master.selectVariant(maxBandwidth = 500_000)!!.bandwidth)
    }

    @Test
    fun parsesMediaPlaylistSegments() {
        val text = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:10
            #EXTINF:6.000,
            seg10.ts
            #EXTINF:5.5,
            seg11.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val media = HlsPlaylistParser.parseMedia(text, "https://cdn.example.com/live/index.m3u8")
        assertEquals(6, media.targetDurationSec)
        assertEquals(10, media.mediaSequence)
        assertFalse(media.isLive)
        assertEquals(2, media.segments.size)
        assertEquals("https://cdn.example.com/live/seg10.ts", media.segments[0].url)
        assertEquals(6_000_000, media.segments[0].durationUs)
        assertEquals(10, media.segments[0].sequence)
        assertEquals(5_500_000, media.segments[1].durationUs)
        assertEquals(11, media.segments[1].sequence)
    }

    @Test
    fun livePlaylistWithoutEndlistIsLive() {
        val text = "#EXTM3U\n#EXT-X-TARGETDURATION:2\n#EXTINF:2.0,\na.ts\n"
        assertTrue(HlsPlaylistParser.parseMedia(text).isLive)
    }

    @Test
    fun detectsMasterPlaylist() {
        assertTrue(HlsPlaylistParser.isMaster("#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1\nx.m3u8"))
        assertFalse(HlsPlaylistParser.isMaster("#EXTM3U\n#EXTINF:2.0,\nx.ts"))
    }
}
