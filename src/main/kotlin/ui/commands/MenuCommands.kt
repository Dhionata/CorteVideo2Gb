package ui.commands

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import data.fileUtilities.RequiredSpaceEstimator
import ui.OperationCancelledException
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.ResourceBundle
import org.slf4j.LoggerFactory

/**
 * Interface que define um comando do menu da aplicação.
 * Cada implementação lida com uma operação específica de mídia.
 */
interface MenuCommand {
    fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    )
}

/**
 * Função utilitária inline para unificar e centralizar o tratamento de erros e exceções
 * comuns de interface gráfica de usuário (DRY).
 */
inline fun runSafe(
    logger: org.slf4j.Logger,
    userNotifier: UserNotifier,
    errorMessage: String,
    action: () -> Unit
) {
    try {
        action()
    } catch (e: OperationCancelledException) {
        throw e
    } catch (e: Exception) {
        logger.error(errorMessage, e)
        userNotifier.showError("$errorMessage\n${e.message}")
    }
}

class CutCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(CutCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(true)
        logger.info("Cut option selected for files: ${selectedFiles.joinToString { it.name }}")
        val requiredSpace = RequiredSpaceEstimator.cut(selectedFiles)

        if (fileUtilities.hasEnoughSpace(requiredSpace, selectedFiles)) {
            selectedFiles.forEach { file ->
                runSafe(logger, userNotifier, messages.getString("erro_processar_arquivo")) {
                    dependencies.cutter.cut(file)
                }
            }
            userNotifier.showInfo(messages.getString("corte_concluido"))
        } else {
            userNotifier.showWarning(messages.getString("sem_espaco_livre"))
        }
    }
}

class MergeCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(MergeCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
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
                    runSafe(logger, userNotifier, messages.getString("erro_mesclar_arquivos")) {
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

class JoinCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(JoinCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        runSafe(logger, userNotifier, messages.getString("erro_unir_arquivos")) {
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

class SubtitleCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(SubtitleCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
        val file2 = if (selectedFiles.size < 2) {
            fileSelector.selectVideoFiles(ignoreSize = true).first()
        } else {
            selectedFiles[1]
        }

        val listOfLegendsExtensions = listOf("srt", "ass")
        val videoFile = if (selectedFiles.first().extension.lowercase() !in listOfLegendsExtensions) {
            selectedFiles.first()
        } else {
            file2
        }
        val subtitleFile = if (file2.extension.lowercase() in listOfLegendsExtensions) {
            file2
        } else {
            selectedFiles.first()
        }
        logger.info("Subtitle option selected for video: ${videoFile.name} and subtitle: ${subtitleFile.name}")

        val requiredSpace = RequiredSpaceEstimator.subtitle(videoFile, subtitleFile)
        if (fileUtilities.hasEnoughSpace(requiredSpace, listOf(videoFile, subtitleFile))) {
            runSafe(logger, userNotifier, messages.getString("erro_adicionar_legendas")) {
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

class AudioAdjustmentCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(AudioAdjustmentCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(ignoreSize = true)
        logger.info("Audio adjustment option selected for files: ${selectedFiles.joinToString { it.name }}")
        val requiredSpace = RequiredSpaceEstimator.audioAdjustment(selectedFiles)

        if (fileUtilities.hasEnoughSpace(requiredSpace, selectedFiles)) {
            runSafe(logger, userNotifier, messages.getString("erro_ajustar_audio")) {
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

class RecodeCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(RecodeCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        val selectedFiles = fileSelector.selectVideoFiles(ignoreSize = true)
        logger.info("Recode option selected for files: ${selectedFiles.joinToString { it.name }}")

        if (fileUtilities.hasEnoughSpace(RequiredSpaceEstimator.recode(selectedFiles), selectedFiles)) {
            runSafe(logger, userNotifier, messages.getString("erro_reencodar")) {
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

class QualityCalculationCommand : MenuCommand {
    private val logger = LoggerFactory.getLogger(QualityCalculationCommand::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        runSafe(logger, userNotifier, messages.getString("erro_quality_calculator")) {
            var originalVideo: File
            var distortedVideo: File
            do {
                originalVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
                distortedVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
            } while (originalVideo.length() == 0L || distortedVideo.length() == 0L)
            logger.info("Quality calculation option selected for original: ${originalVideo.name} and distorted: ${distortedVideo.name}")

            val qualityResult = dependencies.qualityCalculator.calculateComparison(originalVideo, distortedVideo)
            userNotifier.showInfo(qualityResult)
        }
    }
}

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

class DoviToHdr10PlusCommand : MenuCommand {
    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        val videoFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
        dependencies.doviConversionRunner.runConversion(
            videoFiles,
            dependencies.doviToHdr10Plus,
            "DoVi to HDR10+",
            userNotifier,
            messages
        )
    }
}

class DoviToHdr10PlusDynamicCommand : MenuCommand {
    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle
    ) {
        val videoFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)
        dependencies.doviConversionRunner.runConversion(
            videoFiles,
            dependencies.doviToHdr10PlusDynamic,
            "DoVi to HDR10+ Dynamic",
            userNotifier,
            messages
        )
    }
}
