package mp4.converter

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.*

class ConvertToMp4Command : MenuCommand {
    private val logger = LoggerFactory.getLogger(ConvertToMp4Command::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_converter")) {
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
