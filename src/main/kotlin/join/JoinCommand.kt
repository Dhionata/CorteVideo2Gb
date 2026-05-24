package join

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import java.util.*
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier

class JoinCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(JoinCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_unir_arquivos")) {
            val selectedFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
            logger.info("Join option selected for files: ${selectedFiles.joinToString { it.name }}")

            if (selectedFiles.size < 2) {
                throw IllegalArgumentException(messages.getString("selecione_mais_de_dois_arquivos_para_unir"))
            }

            val requiredSpace = RequiredSpaceEstimator.join(selectedFiles)
            if (fileUtilities.hasEnoughSpace(requiredSpace, selectedFiles)) {
                logger.info("Analyzing ${selectedFiles.size} files before joining.")
                val analysisResults = selectedFiles.map { dependencies.mediaAnalyser.analyse(it) }
                dependencies.join.joinFiles(analysisResults)
                userNotifier.showInfo(messages.getString("arquivos_unidos_sucesso"))
            } else {
                userNotifier.noFreeSpace()
            }
        }
    }
}
