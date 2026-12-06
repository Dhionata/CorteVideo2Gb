package download.m3u8

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.File

class M3u8FfmpegCommandBuilderTest {
    private val builder = M3u8FfmpegCommandBuilder()

    @Test
    fun buildAlwaysUsesStreamCopyWithoutAnyReencodingFlags() {
        val metadata = M3u8PlaylistMetadata(
            effectiveUrl = "https://cdn.example.com/video/index.m3u8",
            isDirectMediaPlaylist = true,
            totalDurationSeconds = 120.0,
        )
        val outputFile = File("C:/videos/out.mp4")

        val command = builder.build(
            metadata = metadata,
            outputFile = outputFile,
            outputFormat = M3u8OutputFormat.MP4,
            referer = "https://site.example.com/",
            userAgent = "Mozilla/5.0",
        ).toList()

        val codecIdx = command.indexOf("-c")
        assertTrue(codecIdx >= 0 && command[codecIdx + 1] == "copy")

        val forbiddenReencodeTokens = setOf("-c:v", "-c:a", "-c:s", "-vcodec", "-acodec", "-crf", "-b:v", "-vf", "-af", "libx264", "libx265", "aac", "mov_text")
        assertTrue(command.none { it in forbiddenReencodeTokens }, "Command must never include re-encoding tokens: $command")

        val whitelistIdx = command.indexOf("-protocol_whitelist")
        assertTrue(whitelistIdx >= 0)
        assertFalse(command[whitelistIdx + 1].split(',').contains("file"))

        assertTrue(command.containsAll(listOf("-allowed_extensions", "ALL", "-http_persistent", "1", "-http_multiple", "1", "-seg_max_retry", "5", "-f", "hls")))
        assertTrue(command.containsAll(listOf("-movflags", "+faststart")))

        val inputIdx = command.indexOf("-i")
        assertTrue(command.indexOf("-referer") in 0 until inputIdx)
        assertTrue(command.indexOf("-user_agent") in 0 until inputIdx)
        assertEquals(metadata.effectiveUrl, command[inputIdx + 1])

        // MP4 maps video + audio only (no subtitles/data to avoid WebVTT re-encoding or timed_id3 failures)
        assertTrue(command.contains("0:v?"))
        assertTrue(command.contains("0:a?"))
        assertFalse(command.contains("0:s?"))
        assertEquals(outputFile.path, command.last())
    }

    @Test
    fun buildMapsSelectedProgramWithSubtitlesForMkvAndOmitsFaststart() {
        val metadata = M3u8PlaylistMetadata(
            effectiveUrl = "https://cdn.example.com/master.m3u8",
            selectedProgramIndex = 2,
            totalDurationSeconds = 300.0,
        )
        val outputFile = File("C:/videos/out.mkv")

        val command = builder.build(metadata, outputFile, M3u8OutputFormat.MKV).toList()

        assertTrue(command.contains("0:p:2:v?"))
        assertTrue(command.contains("0:p:2:a?"))
        assertTrue(command.contains("0:p:2:s?"))
        assertTrue(command.containsAll(listOf("-c", "copy")))
        assertFalse(command.contains("-movflags"))
    }

    @Test
    fun buildOmitsExplicitMapWhenPlaylistWasNotPreInspected() {
        val metadata = M3u8PlaylistMetadata(
            effectiveUrl = "https://cdn.example.com/unknown.m3u8",
        )
        val outputFile = File("C:/videos/out.ts")

        val command = builder.build(metadata, outputFile, M3u8OutputFormat.TS).toList()

        assertFalse(command.contains("-map"))
        assertTrue(command.containsAll(listOf("-c", "copy")))
        assertFalse(command.contains("-movflags"))
    }

    @Test
    fun buildDashCommandUsesDashDemuxerOmitsHlsOnlyOptionsAndKeepsStreamCopy() {
        val metadata = M3u8PlaylistMetadata(
            effectiveUrl = "https://cdn.example.com/stream/manifest.mpd",
            sourceType = StreamSourceType.DASH_MANIFEST,
        )
        val outputFile = File("C:/videos/dash_out.mp4")

        val command = builder.build(metadata, outputFile, M3u8OutputFormat.MP4).toList()

        assertTrue(command.containsAll(listOf("-f", "dash", "-allowed_extensions", "ALL", "-c", "copy", "-movflags", "+faststart")))
        assertFalse(command.contains("-http_persistent"))
        assertFalse(command.contains("-http_multiple"))
        assertFalse(command.contains("-seg_max_retry"))
    }

    @Test
    fun buildRemuxCommandCopiesStreamsWithoutReencoding() {
        val command = builder.buildRemuxCommand(
            inputFile = File("C:/temp/seq.mp4"),
            outputFile = File("C:/videos/final.mkv"),
            outputFormat = M3u8OutputFormat.MKV,
        ).toList()

        assertTrue(command.containsAll(listOf("-i", File("C:/temp/seq.mp4").path, "-map", "0:v?", "-map", "0:a?", "-map", "0:s?", "-c", "copy")))
        assertFalse(command.contains("-movflags"))
        assertEquals(File("C:/videos/final.mkv").path, command.last())
    }
}
