package ui.commands

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.ResourceBundle
import org.slf4j.LoggerFactory

class ChangeExtensionCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(ChangeExtensionCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        runSafe(logger, userNotifier, messages.getString("erro_extension")) {
            fileSelector.selectVideoFiles(true).forEach { file ->
                logger.info("Change extension option selected for file: ${file.name}")
                if (!dependencies.changeExtension.changeExtension(file)) {
                    userNotifier.showError("${file.name} != .mp4")
                }
            }
        }
    }
}
