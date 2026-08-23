package audio.adjust

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.*

class AudioAdjustmentCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(AudioAdjustmentCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
        logger.info("Audio adjustment option selected for files: ${selectedFiles.joinToString { it.name }}")
        val requiredSpace = RequiredSpaceEstimator.audioAdjustment(selectedFiles)

        if (fileUtilities.hasEnoughSpace(requiredSpace, selectedFiles)) {
            SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_ajustar_audio")) {
                selectedFiles.forEach { file ->
                    logger.info("Analyzing file for audio adjustment: ${file.name}")
                    val analysisResult = dependencies.mediaAnalyser.analyse(file)
                    dependencies.audioAdjustment.adjustAudio(analysisResult)
                }
                userNotifier.showInfo(messages.getString("audio_ajustado_sucesso"))
            }
        } else {
            userNotifier.noFreeSpace()
        }
    }
}
