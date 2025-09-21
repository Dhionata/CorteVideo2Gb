package video

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.util.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import ui.progress.Progress
import ui.progress.ProgressDefault
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider

class CodecsProviderTest {

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)

    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)
    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)

    @Test
    fun testGetAvailableCodecs() {
        assertDoesNotThrow {
            codecsProvider.getAvailableCodecs()
        }
    }
}
