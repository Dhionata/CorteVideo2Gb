package join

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
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider

class JoinTest {
    private val file: File = File("src/test/resources/test.mkv")
    private val files: List<File> = listOf(file, file) // Dummy list of files

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
    private val join: Join = FfmpegJoin(commandRunner, fileUtilities, codecsProvider, userNotifier)

    @Test
    fun joinFilesTest() {
        val analysisResults = files.map {
            MediaAnalysisResult(
                SimplifiedMediaFile(originalFile = it),
                listOf(SimplifiedVideoStream()),
                listOf(SimplifiedAudioStream()),
                listOf(SimplifiedSubtitleStream())
            )
        }

        Assertions.assertDoesNotThrow {
            join.joinFiles(analysisResults)
        }
    }
}
