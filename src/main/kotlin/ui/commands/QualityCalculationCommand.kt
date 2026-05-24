package ui.commands

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.ResourceBundle
import org.slf4j.LoggerFactory

class QualityCalculationCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(QualityCalculationCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        runSafe(logger, userNotifier, messages.getString("erro_quality_calculator")) {
            var originalVideo: File
            var distortedVideo: File
            do {
                originalVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
                distortedVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
            } while (originalVideo.length() == 0L || distortedVideo.length() == 0L)
            logger.info("Quality calculation option selected for original: ${originalVideo.name} and distorted: ${distortedVideo.name}")

            val qualityResult = dependencies.qualityCalculator.calculateComparison(originalVideo, distortedVideo)
            userNotifier.showInfo(qualityResult)
        }
    }
}
