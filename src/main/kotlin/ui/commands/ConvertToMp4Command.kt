package ui.commands

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.ResourceBundle
import org.slf4j.LoggerFactory

class ConvertToMp4Command : MenuCommand {
    private val logger = LoggerFactory.getLogger(ConvertToMp4Command::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        runSafe(logger, userNotifier, messages.getString("erro_converter")) {
            val videoFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
            logger.info("Convert to MP4 option selected for files: ${videoFiles.joinToString { it.name }}")

            if (!fileUtilities.hasEnoughSpace(RequiredSpaceEstimator.convertToMp4(videoFiles), videoFiles)) {
                userNotifier.noFreeSpace()
                return
            }

            videoFiles.forEach { dependencies.converterMp4.convertToMp4(it) }
            userNotifier.showInfo(messages.getString("converter_concluido"))
        }
    }
}
