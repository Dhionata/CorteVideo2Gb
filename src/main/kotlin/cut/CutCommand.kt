package cut

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.*

class CutCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(CutCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(true)
        logger.info("Cut option selected for files: ${selectedFiles.joinToString { it.name }}")
        val requiredSpace = RequiredSpaceEstimator.cut(selectedFiles)

        if (fileUtilities.hasEnoughSpace(requiredSpace, selectedFiles)) {
            selectedFiles.forEach { file ->
                SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_processar_arquivo")) {
                    dependencies.cutter.cut(file)
                }
            }
            userNotifier.showInfo(messages.getString("corte_concluido"))
        } else {
            userNotifier.showWarning(messages.getString("sem_espaco_livre"))
        }
    }
}
