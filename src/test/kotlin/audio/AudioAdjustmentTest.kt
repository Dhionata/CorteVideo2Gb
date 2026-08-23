package audio

import audio.adjust.FfmpegAudioAdjustment
import data.MediaAnalysisResult
import data.Message
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.timeCalculator.DefaultTimeCalculator
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import support.FakeUserNotifier
import support.RecordingCommandRunner
import java.io.File
import java.util.*

class AudioAdjustmentTest {
    @Test
    fun adjustAudioBuildsCommandWithoutInteractiveDependencies() {
        val messages: ResourceBundle = Message().messages
        val commandRunner = RecordingCommandRunner()
        val audioAdjustment =
            FfmpegAudioAdjustment(
                userNotifier = FakeUserNotifier(),
                commandRunner = commandRunner,
                fileUtilities = FileUtilitiesDefault(),
                timeCalculator = DefaultTimeCalculator(),
                messages = messages
            )

        val file = File("src/test/resources/test.mkv")
        val analysisResult =
            MediaAnalysisResult(
                SimplifiedMediaFile(originalFile = file, duration = "00:00:10.000"),
                listOf(SimplifiedVideoStream(index = "0")),
                listOf(SimplifiedAudioStream(index = "1", codec = "aac")),
                listOf(SimplifiedSubtitleStream(index = "2"))
            )

        assertDoesNotThrow { audioAdjustment.adjustAudio(analysisResult) }
        assertTrue(commandRunner.commands.single().contains("ffmpeg"))
    }
}
