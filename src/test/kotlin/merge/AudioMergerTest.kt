package merge

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.MediaAnalysisResult
import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.video.SimplifiedVideoStream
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

class AudioMergerTest {
    private val file1: File = File("src/test/resources/test.mkv")
    private val file2: File = File("src/test/resources/test.mp4")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streamsImplementations = setOf<Streams>(FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator))
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner)
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val audioMerger: AudioMerger = FfprobeAudioMerger(streamsImplementations, audioStreamToFlac, userNotifier, commandRunner, fileUtilities, timeCalculator)

    @Test
    fun mergeTest() {
        val analysisResult1 = MediaAnalysisResult(
            SimplifiedMediaFile(originalFile = file1),
            listOf(SimplifiedVideoStream()),
            listOf(SimplifiedAudioStream()),
            listOf(SimplifiedSubtitleStream())
        )
        val analysisResult2 = MediaAnalysisResult(
            SimplifiedMediaFile(originalFile = file2),
            listOf(SimplifiedVideoStream()),
            listOf(SimplifiedAudioStream()),
            listOf(SimplifiedSubtitleStream())
        )

        Assertions.assertDoesNotThrow { audioMerger.merge(analysisResult1, analysisResult2) }
    }
}
