package download.m3u8

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.io.File

class YtDlpCommandBuilderTest {
    @Test
    fun buildsMaxResolutionStreamCopyCommandWithoutAnyReencoding() {
        val builder = YtDlpCommandBuilder(ffmpegLocationProvider = { "C:/tools/ffmpeg/bin" })
        val outDir = File("C:/Users/test/Downloads")

        val cmd = builder.build(
            executable = "C:/tools/yt-dlp.exe",
            url = "https://example.com/watch?v=123",
            outputDirectory = outDir,
            outputFormat = M3u8OutputFormat.MP4,
            customBaseName = "Meu_Video",
            referer = "https://example.com/",
            userAgent = "Mozilla/5.0",
        ).toList()

        assertEquals("C:/tools/yt-dlp.exe", cmd.first())
        assertTrue(cmd.containsAll(listOf("--no-playlist", "--no-simulate", "--newline", "--progress", "--windows-filenames")))
        assertTrue(cmd.containsAll(listOf("--concurrent-fragments", "8")))
        assertTrue(cmd.containsAll(listOf("-f", "bestvideo+bestaudio/best")))
        assertTrue(cmd.containsAll(listOf("-S", "res,fps,hdr,br")))
        assertTrue(cmd.containsAll(listOf("--ffmpeg-location", "C:/tools/ffmpeg/bin")))
        assertTrue(cmd.containsAll(listOf("--merge-output-format", "mp4", "--remux-video", "mp4")))
        assertTrue(cmd.containsAll(listOf("--referer", "https://example.com/", "--user-agent", "Mozilla/5.0")))
        assertTrue(cmd.containsAll(listOf("-P", outDir.absolutePath, "-o", "Meu_Video.%(ext)s")))
        assertTrue(cmd.containsAll(listOf("--print", "after_move:${YtDlpCommandBuilder.OUTPUT_PATH_PREFIX}%(filepath)s")))
        assertFalse(cmd.contains("--recode-video"))
        assertFalse(cmd.contains("--extract-audio"))

        val sepIndex = cmd.indexOf("--")
        assertTrue(sepIndex >= 0)
        assertEquals("https://example.com/watch?v=123", cmd[sepIndex + 1])
    }

    @Test
    fun usesDefaultTitleTemplateAndMkvRemuxWhenRequested() {
        val builder = YtDlpCommandBuilder(ffmpegLocationProvider = { null })
        val outDir = File("C:/Users/test/Downloads")

        val cmd = builder.build(
            executable = "yt-dlp",
            url = "https://example.com/video",
            outputDirectory = outDir,
            outputFormat = M3u8OutputFormat.MKV,
        ).toList()

        assertTrue(cmd.containsAll(listOf("--merge-output-format", "mkv", "--remux-video", "mkv")))
        assertTrue(cmd.contains("%(title).100B [%(id)s].%(ext)s"))
        assertFalse(cmd.contains("--ffmpeg-location"))
    }
}
