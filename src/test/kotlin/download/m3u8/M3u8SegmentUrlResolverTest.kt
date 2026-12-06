package download.m3u8

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class M3u8SegmentUrlResolverTest {
    private val resolver = M3u8SegmentUrlResolver()

    @Test
    fun identifiesSegmentUrlsAndIgnoresPlaylists() {
        assertTrue(
            resolver.isLikelySegmentUrl(
                "https://video-am.xhcdn.com/y7-9FK09qndbglO_ZBJ7pA==,1796576400/media=hls4/multi=256x144:144p:,3840x2160:2160p:/029/268/656/2160p.av1.mp4/seg-9-v1-a1.m4s"
            )
        )
        assertTrue(resolver.isLikelySegmentUrl("https://cdn.example.com/hls/segment-12.ts"))
        assertTrue(resolver.isLikelySegmentUrl("https://cdn.example.com/hls/init-0-v1.mp4"))

        assertFalse(resolver.isLikelySegmentUrl("https://cdn.example.com/hls/master.m3u8"))
        assertFalse(resolver.isLikelySegmentUrl("https://cdn.example.com/hls/index-v1-a1.m3u8"))
        assertFalse(resolver.isLikelySegmentUrl("https://cdn.example.com/hls/manifest?id=123"))
    }

    @Test
    fun buildsOrderedPlaylistCandidatesPreservingSpecialCdnPathCharacters() {
        val segmentUrl =
            "https://video-am.xhcdn.com/y7-9FK09qndbglO_ZBJ7pA==,1796576400/media=hls4/multi=256x144:144p:,426x240:240p:,854x480:480p:,1280x720:720p:,1920x1080:1080p:,3840x2160:2160p:/029/268/656/2160p.av1.mp4/seg-9-v1-a1.m4s"

        val candidates = resolver.buildPlaylistCandidates(segmentUrl)

        assertEquals(
            "https://video-am.xhcdn.com/y7-9FK09qndbglO_ZBJ7pA==,1796576400/media=hls4/multi=256x144:144p:,426x240:240p:,854x480:480p:,1280x720:720p:,1920x1080:1080p:,3840x2160:2160p:/029/268/656/2160p.av1.mp4/index-v1-a1.m3u8",
            candidates[0]
        )
        assertTrue(
            candidates.contains(
                "https://video-am.xhcdn.com/y7-9FK09qndbglO_ZBJ7pA==,1796576400/media=hls4/multi=256x144:144p:,426x240:240p:,854x480:480p:,1280x720:720p:,1920x1080:1080p:,3840x2160:2160p:/029/268/656/2160p.av1.mp4/index.m3u8"
            )
        )
        assertTrue(
            candidates.contains(
                "https://video-am.xhcdn.com/y7-9FK09qndbglO_ZBJ7pA==,1796576400/media=hls4/multi=256x144:144p:,426x240:240p:,854x480:480p:,1280x720:720p:,1920x1080:1080p:,3840x2160:2160p:/029/268/656/master.m3u8"
            )
        )
        assertTrue(
            candidates.contains(
                "https://video-am.xhcdn.com/y7-9FK09qndbglO_ZBJ7pA==,1796576400/media=hls4/multi=256x144:144p:,426x240:240p:,854x480:480p:,1280x720:720p:,1920x1080:1080p:,3840x2160:2160p:/029/268/656/2160p.av1.mp4/manifest.mpd"
            )
        )
    }

    @Test
    fun parsesSequenceTemplateForHls4SegmentWithoutConfusingTrackNumbers() {
        val segmentUrl =
            "https://video-am.xhcdn.com/token/media=hls4/029/268/656/2160p.av1.mp4/seg-9-v1-a1.m4s"

        val template = resolver.parseSequenceTemplate(segmentUrl)!!

        assertEquals("seg-", template.filePrefix)
        assertEquals(9, template.segmentNumber)
        assertEquals("-v1-a1", template.fileSuffix)
        assertEquals("m4s", template.extension)
        assertTrue(template.isFmp4)
        assertEquals(
            "https://video-am.xhcdn.com/token/media=hls4/029/268/656/2160p.av1.mp4/seg-10-v1-a1.m4s",
            template.segmentUrl(10)
        )
        assertEquals(
            "https://video-am.xhcdn.com/token/media=hls4/029/268/656/2160p.av1.mp4/init-v1-a1.mp4",
            template.initSegmentCandidates().first()
        )
    }
}
