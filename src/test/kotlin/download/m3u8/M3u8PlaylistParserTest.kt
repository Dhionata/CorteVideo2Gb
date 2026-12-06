package download.m3u8

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class M3u8PlaylistParserTest {
    private val parser = M3u8PlaylistParser()

    @Test
    fun parseMediaDurationSecondsSumsExtInfDurations() {
        val mediaPlaylist = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-TARGETDURATION:6
            #EXTINF:6.006,
            seg0.ts
            #EXTINF:6,
            seg1.ts
            #EXTINF:4.5,title text
            seg2.ts
            #EXT-X-ENDLIST
        """.trimIndent()

        val duration = parser.parseMediaDurationSeconds(mediaPlaylist)
        assertNotNull(duration)
        assertEquals(16.506, duration!!, 0.0001)
    }

    @Test
    fun parseMasterPlaylistSelectsHighestBandwidthVariantAndResolvesRelativeUri() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360
            low/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080
            high/index.m3u8?token=xyz
            #EXT-X-STREAM-INF:BANDWIDTH=2500000,RESOLUTION=1280x720
            mid/index.m3u8
        """.trimIndent()

        val selection = parser.parseMasterPlaylist(master, "https://cdn.example.com/movies/123/master.m3u8")

        assertNotNull(selection)
        assertEquals("https://cdn.example.com/movies/123/high/index.m3u8?token=xyz", selection!!.variantUrl)
        assertEquals(1, selection.programIndex)
        assertFalse(selection.hasExternalMediaRenditions)
    }

    @Test
    fun parseMasterPlaylistDetectsExternalMediaRenditionsAndBreaksBandwidthTiesByResolution() {
        val master = """
            #EXTM3U
            #EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID="aud",NAME="Portuguese",URI="audio_pt.m3u8"
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720,AUDIO="aud"
            v720.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080,AUDIO="aud"
            v1080.m3u8
        """.trimIndent()

        val selection = parser.parseMasterPlaylist(master, "https://cdn.example.com/show/master.m3u8")

        assertNotNull(selection)
        assertEquals("https://cdn.example.com/show/v1080.m3u8", selection!!.variantUrl)
        assertEquals(1, selection.programIndex)
        assertTrue(selection.hasExternalMediaRenditions)
    }

    @Test
    fun parseMasterPlaylistReturnsNullForMediaPlaylistOrNonM3u8Content() {
        assertNull(parser.parseMasterPlaylist("#EXTM3U\n#EXTINF:5.0,\nseg0.ts", "https://example.com/index.m3u8"))
        assertNull(parser.parseMasterPlaylist("<html>not a playlist</html>", "https://example.com/index.m3u8"))
        assertNull(parser.parseMediaDurationSeconds("<html>not a playlist</html>"))
    }
}
