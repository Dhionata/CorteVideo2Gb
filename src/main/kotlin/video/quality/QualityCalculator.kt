package video.quality

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import ui.fileSelector.JFileChooserVideoFileSelector
import ui.fileSelector.VideoFileSelector
import java.io.File
import java.util.logging.Logger

class QualityCalculator(
    private val videoFileSelector: VideoFileSelector = JFileChooserVideoFileSelector(),
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) {
    private val logger = Logger.getLogger(this.javaClass.name)

    fun calculateComparison(): String {
        val videoFiles = videoFileSelector.selectVideoFiles(true, true)

        if (videoFiles.size != 2) {
            throw IllegalArgumentException("2 files only!")
        }

        val originalVideo: File
        val distortedVideo: File

        if (videoFiles[0].length() >= videoFiles[1].length()) {
            originalVideo = videoFiles[0]
            distortedVideo = videoFiles[1]
        } else {
            originalVideo = videoFiles[1]
            distortedVideo = videoFiles[0]
        }

        logger.info("Original Video (Reference): ${originalVideo.name} - Size: ${originalVideo.length()} bytes")
        logger.info("Distorted Video: ${distortedVideo.name} - Size: ${distortedVideo.length()} bytes")

        val availableMethods = arrayOf("libvmaf", "ssim", "psnr")
        val selectedMethod = userNotifier.selectComparisonMethod(availableMethods)
        logger.info("Selected comparison method: $selectedMethod")

        val command = arrayOf(
            "ffmpeg", "-i", distortedVideo.absolutePath, "-i", originalVideo.absolutePath, "-filter_complex", selectedMethod, "-f", "null", "-"
        )

        val result = commandRunner.runCommand(command).second
        return result.split("\n").first { "[Parsed" in it && it.lowercase().contains("y:") || "libvmaf" in it && "VMAF score:" in it }
    }
}
