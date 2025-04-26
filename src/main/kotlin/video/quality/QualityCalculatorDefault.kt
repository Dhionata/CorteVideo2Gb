package video.quality

import data.command.CommandRunner
import ui.userNotifier.UserNotifier
import video.quality.psnr.PsnrGpuStrategy
import video.quality.psnr.PsnrStrategy
import video.quality.ssim.SsimGpuStrategy
import video.quality.ssim.SsimStrategy
import video.quality.vmaf.VmafCpuStrategy
import video.quality.vmaf.VmafGpuStrategy
import java.io.File
import java.util.logging.Logger

class QualityCalculatorDefault(
    private val commandRunner: CommandRunner,
    private val userNotifier: UserNotifier,
    private val availableStrategies: List<ComparisonStrategy> = listOf(
        VmafCpuStrategy(), VmafGpuStrategy(), SsimStrategy(), SsimGpuStrategy(), PsnrStrategy(), PsnrGpuStrategy()
    ),
) : QualityCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateComparison(videoFiles: List<File>): String {
        if (videoFiles.size != 2) {
            throw IllegalArgumentException("2 files only!")
        }

        val (originalVideo, distortedVideo) = determineOriginalAndDistorted(videoFiles)
        logger.info("Original Video (Reference): ${originalVideo.name} - Size: ${originalVideo.length()} bytes")
        logger.info("Distorted Video: ${distortedVideo.name} - Size: ${distortedVideo.length()} bytes")

        val selectedStrategy = selectStrategy()
        logger.info("Selected comparison strategy: ${selectedStrategy.displayName}")

        val commandArgs = buildCommand(selectedStrategy, originalVideo, distortedVideo)
        logger.info("Executing command: ${commandArgs.joinToString(" ")}")

        val resultOutput = commandRunner.runCommand(commandArgs.toTypedArray()).second

        return selectedStrategy.parseResult(resultOutput) ?: "Could not parse comparison result for ${selectedStrategy.displayName} from FFmpeg output."
    }

    private fun determineOriginalAndDistorted(videoFiles: List<File>): Pair<File, File> {
        return if (videoFiles[0].length() >= videoFiles[1].length()) {
            Pair(videoFiles[0], videoFiles[1])
        } else {
            Pair(videoFiles[1], videoFiles[0])
        }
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
