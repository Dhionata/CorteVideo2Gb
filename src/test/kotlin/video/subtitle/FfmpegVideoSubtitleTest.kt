package video.subtitle

import data.command.CommandRunner
import data.fileUtilities.FileUtilitiesDefault
import data.timeCalculator.DefaultTimeCalculator
import java.io.File
import java.nio.file.Files
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.StaticStreams

class FfmpegVideoSubtitleTest {
    private val subtitleService =
        FfmpegVideoSubtitle(
            commandRunner =
                object : CommandRunner {
                    override fun runCommand(
                        command: Array<String>,
                        workingDirectory: File?,
                        totalDuration: Double?,
                        totalFrames: Long?,
                    ): Pair<Int, String> = Pair(0, "")
                },
            fileUtilities = FileUtilitiesDefault(),
            codecsProvider =
                object : video.codecs.CodecsProvider {
                    override fun getAvailableCodecs(): Array<String> = arrayOf("libx264")
                },
            userNotifier = FakeUserNotifier(),
            streamsImplementations = setOf(StaticStreams(emptyList())),
            timeCalculator = DefaultTimeCalculator()
        )

    @Test
    fun prepareSubtitleFilterInputCreatesSafeCopyInVideoDirectory() {
        val videoDirectory = Files.createTempDirectory("video-dir").toFile()
        val originalSubtitle = File(videoDirectory.parentFile, "legenda original'.srt").apply {
            writeText("1\n00:00:00,000 --> 00:00:01,000\nOi")
        }

        val copiedSubtitle =
            subtitleService.prepareSubtitleFilterInput(videoDirectory, originalSubtitle)

        assertEquals(videoDirectory.absolutePath, copiedSubtitle.parentFile.absolutePath)
        assertNotEquals(originalSubtitle.name, copiedSubtitle.name)
        assertTrue(copiedSubtitle.exists())
        assertFalse(copiedSubtitle.name.contains(" "))
        assertFalse(copiedSubtitle.name.contains("'"))
    }

    @Test
    fun buildSubtitleFilterEscapesSingleQuotes() {
        val filter = subtitleService.buildSubtitleFilter(File("subtitle_'unsafe.srt"))

        assertTrue(filter.contains("\\'"))
        assertTrue(filter.startsWith("subtitles='"))
    }
}
