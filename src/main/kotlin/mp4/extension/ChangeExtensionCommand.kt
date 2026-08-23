package mp4.extension

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.*

class ChangeExtensionCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(ChangeExtensionCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_extension")) {
            fileSelector.selectVideoFiles(true).forEach { file ->
                logger.info("Change extension option selected for file: ${file.name}")
                if (!dependencies.changeExtension.changeExtension(file)) {
                    userNotifier.showError("${file.name} != .mp4")
                }
            }
        }
    }
}
