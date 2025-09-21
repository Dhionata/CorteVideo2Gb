package data.bitrate

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault

class BitRateCalculatorTest {

    private val file: File = File("src/test/resources/test.mkv")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val commandRunner: CommandRunner = CommandRunnerDefault(progress)

    private val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)

    @Test
    fun calculateBitRateTest() {
        Assertions.assertDoesNotThrow { bitRateCalculator.calculateBitRate(file) }
    }
}
