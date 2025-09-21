package video.reencode

import data.MediaAnalysisResult
import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider

class RecodeTest {

    private val messages: ResourceBundle = Message().messages
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)

    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()

    private val fileRecoder: FileRecoder = FfmpegFileRecoder(codecsProvider, userNotifier, commandRunner, fileUtilities, timeCalculator)

    private val originalVideoFile: File = File("src/test/resources/test.mkv")

    @Test
    fun testRecode() {
        val analysisResult = MediaAnalysisResult(
            SimplifiedMediaFile(originalFile = originalVideoFile),
            listOf(SimplifiedVideoStream()),
            listOf(SimplifiedAudioStream()),
            listOf(SimplifiedSubtitleStream())
        )
        assertDoesNotThrow {
            fileRecoder.recodeFile(analysisResult)
        }
    }
}
