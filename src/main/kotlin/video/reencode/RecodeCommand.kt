package video.reencode

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.*

class RecodeCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(RecodeCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
        logger.info("Recode option selected for files: ${selectedFiles.joinToString { it.name }}")

        if (fileUtilities.hasEnoughSpace(RequiredSpaceEstimator.recode(selectedFiles), selectedFiles)) {
            SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_reencodar")) {
                val expectedSize = userNotifier.expectedSize()
                selectedFiles.forEach { selectedFile ->
                    logger.info("Analyzing file for recode: ${selectedFile.name}")
                    val analysisResult = dependencies.mediaAnalyser.analyse(selectedFile)
                    dependencies.fileRecoder.recodeFile(analysisResult, expectedSize)
                }
            }
        } else {
            userNotifier.noFreeSpace()
        }
    }
}
