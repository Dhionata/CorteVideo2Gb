package video.subtitle

import ApplicationDependencies
import data.MediaAnalyser
import data.MediaAnalysisResult
import data.Message
import data.fileUtilities.FileUtilitiesDefault
import data.timeCalculator.DefaultTimeCalculator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import support.StaticStreams
import ui.fileSelector.VideoFileSelector
import java.io.File
import java.nio.file.Files

class SubtitleCommandTest {

    private val messages = Message().messages
    private val userNotifier = FakeUserNotifier()
    private val fileUtilities = FileUtilitiesDefault()

    @Test
    fun `SubtitleCommand requests video once and subtitle once`() {
        val tempDir = Files.createTempDirectory("subtitleCmdTest").toFile()
        try {
            val videoFile = File(tempDir, "sample.mkv").apply {
                writeBytes(ByteArray(1024))
            }
            val subtitleFile = File(tempDir, "sample.srt").apply {
                writeText("1\n00:00:01,000 --> 00:00:02,000\nHello")
            }

            var videoSelectionCallCount = 0
            var subtitleSelectionCallCount = 0
            var requestedManyForVideo: Boolean? = null

            val fakeFileSelector = object : VideoFileSelector {
                override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
                    videoSelectionCallCount++
                    requestedManyForVideo = many
                    return listOf(videoFile)
                }

                override fun selectSubtitleFile(): File {
                    subtitleSelectionCallCount++
                    return subtitleFile
                }
            }

            var hardSubtitlesCalled = false
            var burnedSubtitleFile: File? = null

            val fakeVideoSubtitle = object : VideoSubtitle {
                override fun hardSubtitles(analysisResult: MediaAnalysisResult, subtitleFile: File) {
                    hardSubtitlesCalled = true
                    burnedSubtitleFile = subtitleFile
                }
            }

            val rawStreamData = listOf(
                mapOf("format_name" to "matroska", "duration" to "10.0"),
                mapOf("codec_type" to "video", "index" to "0", "codec_name" to "h264")
            )
            val fakeMediaAnalyser = MediaAnalyser(setOf(StaticStreams(rawStreamData)))

            val dependencies = ApplicationDependencies(
                userNotifier = userNotifier,
                commandRunner = RecordingCommandRunner(),
                fileUtilities = fileUtilities,
                timeCalculator = DefaultTimeCalculator(),
                messages = messages
            )

            val mediaField = ApplicationDependencies::class.java.getDeclaredField("mediaAnalyser\$delegate")
            mediaField.isAccessible = true
            mediaField.set(dependencies, lazyOf(fakeMediaAnalyser))

            val subtitleField = ApplicationDependencies::class.java.getDeclaredField("videoSubtitle\$delegate")
            subtitleField.isAccessible = true
            subtitleField.set(dependencies, lazyOf(fakeVideoSubtitle))

            val command = SubtitleCommand()
            command.execute(
                dependencies = dependencies,
                fileSelector = fakeFileSelector,
                fileUtilities = fileUtilities,
                userNotifier = userNotifier,
                messages = messages
            )

            assertEquals(1, videoSelectionCallCount, "selectVideoFiles should only be called once, not twice")
            assertEquals(false, requestedManyForVideo, "selectVideoFiles should not request many videos")
            assertEquals(1, subtitleSelectionCallCount, "selectSubtitleFile should be called once")
            assertTrue(hardSubtitlesCalled, "hardSubtitles should be called")
            assertEquals(subtitleFile.absolutePath, burnedSubtitleFile?.absolutePath)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
