package data.bitrate

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressDefault

class BitRateCalculatorTest {

    private val file: File = TODO("Implement your")

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)
    private val streamsImplementations: Set<Streams> = setOf(
        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
    )
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)

    private val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)

    @Test
    fun calculateBitRateTest() {
        Assertions.assertDoesNotThrow { bitRateCalculator.calculateBitRate(file) }
    }
}
