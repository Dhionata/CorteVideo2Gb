package video.quality

import data.command.CommandRunner
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.logging.Logger

class QualityCalculatorDefault(
    private val commandRunner: CommandRunner,
    private val userNotifier: UserNotifier,
) : QualityCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateComparison(originalVideo: File, distortedVideo: File, comparisonStrategy: ComparisonStrategy?): String {

        logger.info("Original Video (Reference): ${originalVideo.name} - Size: ${originalVideo.length()} bytes")
        logger.info("Distorted Video: ${distortedVideo.name} - Size: ${distortedVideo.length()} bytes")

        val selectedStrategy = comparisonStrategy ?: selectStrategy()
        logger.info("Selected comparison strategy: ${selectedStrategy.displayName}")

        val commandArgs = buildCommand(selectedStrategy, originalVideo, distortedVideo)

        val resultOutput = commandRunner.runCommand(commandArgs.toTypedArray()).second

        return selectedStrategy.parseResult(resultOutput) ?: "Could not parse comparison result for ${selectedStrategy.displayName} from FFmpeg output."
    }

    private fun selectStrategy(): ComparisonStrategy {
        val methodNames = availableStrategies.map { it.displayName }.toTypedArray()
        val selectedName = userNotifier.selectComparisonMethod(methodNames)
        return availableStrategies.first { it.displayName == selectedName }
    }

    private fun buildCommand(strategy: ComparisonStrategy, original: File, distorted: File): List<String> {
        val baseCommand = mutableListOf("ffmpeg")
        baseCommand.addAll(strategy.buildFfmpegFilterArgs(original, distorted))
        baseCommand.addAll(listOf("-f", "null", "-"))
        return baseCommand
    }
}
