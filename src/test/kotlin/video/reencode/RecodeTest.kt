package video.reencode

import data.Message
import data.bitrate.BitRateCalculator
import data.bitrate.FfprobeBitrateCalculator
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider
import java.io.File
import java.util.*

class RecodeTest {

    private val messages: ResourceBundle = Message().messages
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)

    private val streamsImplementations: Set<Streams> = setOf(FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator))
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)

    private val fileRecoder: FileRecoder = FfmpegFileRecoder(codecsProvider, userNotifier, streamsImplementations, commandRunner, fileUtilities, bitRateCalculator)

    private val originalVideoFile: File = TODO("Provide one path")

    @Test
    fun testRecode() {
        assertDoesNotThrow {
            fileRecoder.recodeFile(originalVideoFile)
        }
    }
}
