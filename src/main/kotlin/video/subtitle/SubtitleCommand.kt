package video.subtitle

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.util.*

class SubtitleCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(SubtitleCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val videoFiles = fileSelector.selectVideoFiles(ignoreSize = true)
        val videoFile = videoFiles.first()
        val subtitleFile = fileSelector.selectSubtitleFile()

        logger.info("Subtitle option selected for video: ${videoFile.name} and subtitle: ${subtitleFile.name}")

        val requiredSpace = RequiredSpaceEstimator.subtitle(videoFile, subtitleFile)
        if (fileUtilities.hasEnoughSpace(requiredSpace, listOf(videoFile, subtitleFile))) {
            SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_adicionar_legendas")) {
                logger.info("Analyzing file for subtitle burn-in: ${videoFile.name}")
                val analysisResult = dependencies.mediaAnalyser.analyse(videoFile)
                dependencies.videoSubtitle.hardSubtitles(analysisResult, subtitleFile)
                userNotifier.showInfo(messages.getString("legendas_adicionadas_sucesso"))
            }
        } else {
            userNotifier.noFreeSpace()
        }
    }
}
