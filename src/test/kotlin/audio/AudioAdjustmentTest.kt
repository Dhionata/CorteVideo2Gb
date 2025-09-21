package audio

import audio.adjust.AudioAdjustment
import audio.adjust.FfmpegAudioAdjustment
import data.MediaAnalysisResult
import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.MediaFile
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.subtitle.SubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.streams.video.VideoStream
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier

class AudioAdjustmentTest {
    private val file: File = File("src/test/resources/test.mkv")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val audioAdjustment: AudioAdjustment = FfmpegAudioAdjustment(userNotifier, commandRunner, fileUtilities, timeCalculator, messages)

    @Test
    fun adjustAudioTest() {
        // Create dummy analysis result
        val mediaFile: MediaFile = SimplifiedMediaFile(originalFile = file)
        val videoStreams: List<VideoStream> = listOf(SimplifiedVideoStream())
        val audioStreams: List<AudioStream> = listOf(SimplifiedAudioStream())
        val subtitleStreams: List<SubtitleStream> = listOf(SimplifiedSubtitleStream())
        val analysisResult = MediaAnalysisResult(mediaFile, videoStreams, audioStreams, subtitleStreams)

        Assertions.assertDoesNotThrow {
            audioAdjustment.adjustAudio(analysisResult)
        }
    }
}
