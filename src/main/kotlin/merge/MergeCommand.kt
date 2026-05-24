package merge

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import java.util.*
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier

class MergeCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(MergeCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val selectedFile1 = fileSelector.selectVideoFiles(ignoreSize = true)
        val selectedFile2 = fileSelector.selectVideoFiles(ignoreSize = true)
        logger.info(
            "Merge option selected for files: ${selectedFile1.joinToString { it.name }} and ${selectedFile2.joinToString { it.name }}"
        )
        val requiredSpace = RequiredSpaceEstimator.merge(selectedFile1, selectedFile2)

        if (fileUtilities.hasEnoughSpace(requiredSpace, selectedFile1 + selectedFile2)) {
            selectedFile1.forEach { file1 ->
                selectedFile2.forEach { file2 ->
                    SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_mesclar_arquivos")) {
                        logger.info("Analyzing files for merge: ${file1.name}, ${file2.name}")
                        val analysis1 = dependencies.mediaAnalyser.analyse(file1)
                        val analysis2 = dependencies.mediaAnalyser.analyse(file2)
                        dependencies.audioMerger.merge(analysis1, analysis2)
                        userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                    }
                }
            }
        } else {
            userNotifier.noFreeSpace()
        }
    }
}
