package video.quality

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
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.*
import java.util.logging.Logger

class QualityCalculatorTest {

    private val logger = Logger.getLogger(this.javaClass.name)

    private val messages: ResourceBundle = Message().messages
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)

    private val streamsImplementations: Set<Streams> = setOf(FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator))
    private val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)

    private val qualityCalculator: QualityCalculator = QualityCalculatorDefault(commandRunner, userNotifier)

    private val originalVideoFile: File = TODO("Provide one path")

    @Test
    fun testCalculateComparison() {
        assertDoesNotThrow {
            val comparisonStrategies = qualityCalculator.availableStrategies.filter { it.displayName.contains("GPU", true) }

            comparisonStrategies.forEach { comparisonStrategy ->
                originalVideoFile.parentFile.listFiles()?.forEach { file ->
                    if (file != originalVideoFile) {
                        qualityCalculator.calculateComparison(originalVideoFile, file, comparisonStrategy).also { result ->
                            logger.info("Comparison result for ${comparisonStrategy.displayName} between ${originalVideoFile.name} and ${file.name}: $result")
                        }
                    }
                }
            }
        }
    }
}
