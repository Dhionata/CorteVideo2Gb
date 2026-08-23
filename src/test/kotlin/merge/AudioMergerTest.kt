package merge

import data.MediaAnalysisResult
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.timeCalculator.DefaultTimeCalculator
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeAudioStreamToFlac
import support.FakeUserNotifier
import support.RecordingCommandRunner
import support.StaticStreams
import java.io.File

class AudioMergerTest {
    private val file1 = File("src/test/resources/test.mkv")
    private val file2 = File("src/test/resources/test.mp4")

    @Test
    fun mergeBuildsExpectedCommandWithSelectedStreams() {
        val commandRunner = RecordingCommandRunner()
        val userNotifier =
            FakeUserNotifier().apply {
                selectedVideoFile = file1
                selectedAudioStreams =
                    listOf(file1 to SimplifiedAudioStream(index = "1", codec = "aac"))
            }

        val audioMerger =
            FfprobeAudioMerger(
                streamsImplementations = setOf(StaticStreams(emptyList())),
                audioStreamToFlac = FakeAudioStreamToFlac(),
                userNotifier = userNotifier,
                commandRunner = commandRunner,
                fileUtilities = FileUtilitiesDefault(),
                timeCalculator = DefaultTimeCalculator()
            )

        val analysisResult1 =
            MediaAnalysisResult(
                SimplifiedMediaFile(originalFile = file1, duration = "00:00:10.000"),
                listOf(SimplifiedVideoStream(index = "0")),
                listOf(SimplifiedAudioStream(index = "1", codec = "aac")),
                listOf(SimplifiedSubtitleStream(index = "2"))
            )
        val analysisResult2 =
            MediaAnalysisResult(
                SimplifiedMediaFile(originalFile = file2, duration = "00:00:12.000"),
                listOf(SimplifiedVideoStream(index = "0")),
                listOf(SimplifiedAudioStream(index = "1", codec = "aac")),
                listOf(SimplifiedSubtitleStream(index = "2"))
            )

        audioMerger.merge(analysisResult1, analysisResult2)

        val command = commandRunner.commands.single()
        assertTrue(command.containsAll(listOf("ffmpeg", "-hide_banner", "-i", file1.path)))
        assertTrue(command.contains("-map"))
        assertTrue(command.contains("0:1"))
        assertEquals(file1.parentFile.absolutePath, File(command.last()).parentFile.absolutePath)
    }
}
