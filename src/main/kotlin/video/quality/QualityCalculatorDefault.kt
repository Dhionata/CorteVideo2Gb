package video.quality

import data.MediaAnalyser
import data.command.CommandRunner
import data.timeCalculator.TimeCalculator
import java.io.File
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

/**
 * Default implementation of the [QualityCalculator] interface.
 *
 * This class orchestrates the video quality comparison process by selecting a [ComparisonStrategy],
 * building the corresponding FFmpeg command, executing it via [CommandRunner], and parsing the results.
 * If no specific strategy is provided during the calculation call, it prompts the user to select one.
 *
 * @property commandRunner The service used to execute FFmpeg commands.
 * @property userNotifier The service used to prompt the user for strategy selection.
 * @property mediaAnalyser The service used to analyze video properties (like duration) for progress tracking.
 * @property timeCalculator Utility to convert parsed time strings into seconds.
 */
class QualityCalculatorDefault(
    private val commandRunner: CommandRunner,
    private val userNotifier: UserNotifier,
    private val mediaAnalyser: MediaAnalyser,
    private val timeCalculator: TimeCalculator,
) : QualityCalculator {
    companion object {
        private val logger = LoggerFactory.getLogger(QualityCalculatorDefault::class.java)
    }

    /**
     * Calculates the quality difference between two video files using the specified or user-selected strategy.
     *
     * @param originalVideo The reference video file.
     * @param distortedVideo The processed video file.
     * @param comparisonStrategy The strategy to use. If `null`, the user will be prompted to choose.
     * @return A parsed [String] containing the result score from FFmpeg.
     */
    override fun calculateComparison(originalVideo: File, distortedVideo: File, comparisonStrategy: ComparisonStrategy?): String {

        logger.info("Original Video (Reference): ${originalVideo.name} - Size: ${originalVideo.length()} bytes")
        logger.info("Distorted Video: ${distortedVideo.name} - Size: ${distortedVideo.length()} bytes")

        val selectedStrategy = comparisonStrategy ?: selectStrategy()
        logger.info("Selected comparison strategy: ${selectedStrategy.displayName}")

        val commandArgs = buildCommand(selectedStrategy, originalVideo, distortedVideo)

        val analysis = mediaAnalyser.analyse(originalVideo)
        val durationString = analysis.mediaFile.duration
        val totalDuration = durationString?.let { timeCalculator.parseTimeToSeconds(it) }

        val resultOutput = commandRunner.runCommand(commandArgs.toTypedArray(), totalDuration = totalDuration).second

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
