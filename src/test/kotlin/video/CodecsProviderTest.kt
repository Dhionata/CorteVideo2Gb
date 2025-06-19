package video

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import ui.progress.Progress
import ui.progress.ProgressDefault
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider
import java.util.*

class CodecsProviderTest {

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)

    private val streamsImplementations: Set<Streams> = setOf(MediainfoStreams(timeCalculator), FfprobeStreams(timeCalculator))

    private val commandRunner: CommandRunner = CommandRunnerDefault(
        streamsImplementations, progress, timeCalculator
    )
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)

    @Test
    fun testGetAvailableCodecs() {
        assertDoesNotThrow {
            codecsProvider.getAvailableCodecs()
        }
    }
}
