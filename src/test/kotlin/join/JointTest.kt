package join

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault
import java.io.File
import java.util.*

class JoinTest {
    private val files: List<File> = TODO("Implement a list of files to join")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
    )
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)
    private val fileUtilities: FileUtilities = FileUtilitiesDefault()
    private val join: Join = FfmpegJoin(commandRunner, fileUtilities)

    @Test
    fun joinFilesTest() {
        Assertions.assertDoesNotThrow {
            join.joinFiles(files)
        }
    }
}
