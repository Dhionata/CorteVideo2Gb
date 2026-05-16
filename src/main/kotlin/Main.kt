import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.fileUtilities.OutputPathResolver
import data.fileUtilities.RequiredSpaceEstimator
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import dependencies.installer.ProgramInstaller
import dependencies.installer.WingetProgramInstaller
import dependencies.manager.DefaultDependencyManager
import dependencies.manager.DependencyManager
import dependencies.programChecker.DefaultProgramChecker
import dependencies.programChecker.ProgramChecker
import java.io.File
import java.util.*
import org.slf4j.LoggerFactory
import ui.MenuOption
import ui.OperationCancelledException
import ui.ThemeConfig
import ui.fileSelector.JFileChooserVideoFileSelector
import ui.fileSelector.VideoFileSelector
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier

/**
 * The main entry point for the CorteVideo2Gb application.
 *
 * This function initializes the UI theme, sets up the core dependencies, verifies external
 * tool availability (like FFmpeg and MediaInfo), and then enters the main application loop.
 * Within the loop, it prompts the user to select an operation, gathers necessary inputs
 * (like files), and delegates the execution to the appropriate service from [ApplicationDependencies].
 */
fun main() {
    ThemeConfig.setup()
    val messages: ResourceBundle = Message().messages
    val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    val logger = LoggerFactory.getLogger("Main")

    try {
        logger.info("Application starting.")
        val programChecker: ProgramChecker = DefaultProgramChecker()
        val programInstaller: ProgramInstaller = WingetProgramInstaller()
        val dependencyManager: DependencyManager =
            DefaultDependencyManager(programChecker, programInstaller, userNotifier, messages)

        val timeCalculator: TimeCalculator = DefaultTimeCalculator()
        val progress: Progress = ProgressDefault(timeCalculator, messages)
        val commandRunner: CommandRunner = CommandRunnerDefault(progress)

        dependencyManager.checkAndInstallDependencies(commandRunner)

        val fileUtilities: FileUtilities = FileUtilitiesDefault()
        val fileSelector: VideoFileSelector =
            JFileChooserVideoFileSelector(userNotifier, fileUtilities, messages)

        val dependencies =
            ApplicationDependencies(
                userNotifier,
                commandRunner,
                fileUtilities,
                timeCalculator,
                messages
            )

        while (true) {
            val option =
                try {
                    userNotifier.option()
                } catch (e: OperationCancelledException) {
                    logger.info("Main menu closed by user. ${e.message}")
                    break
                }
            logger.info("User selected option: $option")

            try {
                when (MenuOption.fromId(option)) {
                    MenuOption.CUT -> {
                        val selectedFiles = fileSelector.selectVideoFiles(true)
                        logger.info(
                            "Cut option selected for files: ${selectedFiles.joinToString { it.name }}"
                        )

                        val requiredSpace = RequiredSpaceEstimator.cut(selectedFiles)

                        if (hasEnoughSpace(requiredSpace, selectedFiles)) {
                            selectedFiles.forEach { file ->
                                try {
                                    dependencies.cutter.cut(file)
                                } catch (e: OperationCancelledException) {
                                    throw e
                                } catch (e: Exception) {
                                    logger.error("Error processing file ${file.name} for cutting.", e)
                                    userNotifier.showError(
                                        "${messages.getString("erro_processar_arquivo")}\n${e.message}"
                                    )
                                }
                            }
                            userNotifier.showInfo(messages.getString("corte_concluido"))
                        } else {
                            userNotifier.showWarning(messages.getString("sem_espaco_livre"))
                        }
                    }

                    MenuOption.MERGE -> {
                        val selectedFile1 = fileSelector.selectVideoFiles(ignoreSize = true)
                        val selectedFile2 = fileSelector.selectVideoFiles(ignoreSize = true)
                        logger.info(
                            "Merge option selected for files: ${selectedFile1.joinToString { it.name }} and ${selectedFile2.joinToString { it.name }}"
                        )

                        val requiredSpace =
                            RequiredSpaceEstimator.merge(selectedFile1, selectedFile2)

                        if (hasEnoughSpace(requiredSpace, selectedFile1 + selectedFile2)) {
                            selectedFile1.forEach { file1 ->
                                selectedFile2.forEach { file2 ->
                                    try {
                                        logger.info(
                                            "Analyzing files for merge: ${file1.name}, ${file2.name}"
                                        )
                                        val analysis1 = dependencies.mediaAnalyser.analyse(file1)
                                        val analysis2 = dependencies.mediaAnalyser.analyse(file2)
                                        dependencies.audioMerger.merge(analysis1, analysis2)
                                        userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                                    } catch (e: OperationCancelledException) {
                                        throw e
                                    } catch (e: Exception) {
                                        logger.error(
                                            "Error merging files ${file1.name} and ${file2.name}.",
                                            e
                                        )
                                        userNotifier.showError(
                                            "${messages.getString("erro_mesclar_arquivos")}\n${e.message}"
                                        )
                                    }
                                }
                            }
                        } else {
                            userNotifier.noFreeSpace()
                        }
                    }

                    MenuOption.JOIN -> {
                        try {
                            val selectedFiles =
                                fileSelector.selectVideoFiles(many = true, ignoreSize = true)
                            logger.info(
                                "Join option selected for files: ${selectedFiles.joinToString { it.name }}"
                            )

                            if (selectedFiles.size < 2)
                                throw IllegalArgumentException(
                                    messages.getString(
                                        "selecione_mais_de_dois_arquivos_para_unir"
                                    )
                                )

                            val requiredSpace = RequiredSpaceEstimator.join(selectedFiles)

                            if (hasEnoughSpace(requiredSpace, selectedFiles)) {
                                logger.info("Analyzing ${selectedFiles.size} files before joining.")
                                val analysisResults =
                                    selectedFiles.map { dependencies.mediaAnalyser.analyse(it) }
                                dependencies.join.joinFiles(analysisResults)
                                userNotifier.showInfo(messages.getString("arquivos_unidos_sucesso"))
                            } else {
                                userNotifier.noFreeSpace()
                            }
                        } catch (e: OperationCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            logger.error("Error joining files.", e)
                            userNotifier.showError(
                                "${messages.getString("erro_unir_arquivos")}\n${e.message}"
                            )
                        }
                    }

                    MenuOption.SUBTITLE -> {
                        val selectedFiles =
                            fileSelector.selectVideoFiles(many = true, ignoreSize = true)

                        val file2 =
                            if (selectedFiles.size < 2) {
                                fileSelector.selectVideoFiles(ignoreSize = true).first()
                            } else {
                                selectedFiles[1]
                            }

                        val listOfLegendsExtensions = listOf("srt", "ass")
                        val videoFile =
                            if (selectedFiles.first().extension.lowercase() !in
                                listOfLegendsExtensions
                            )
                                selectedFiles.first()
                            else file2
                        val subtitleFile =
                            if (file2.extension.lowercase() in listOfLegendsExtensions) file2
                            else selectedFiles.first()
                        logger.info(
                            "Subtitle option selected for video: ${videoFile.name} and subtitle: ${subtitleFile.name}"
                        )

                        val requiredSpace = RequiredSpaceEstimator.subtitle(videoFile, subtitleFile)

                        if (hasEnoughSpace(requiredSpace, listOf(videoFile, subtitleFile))) {
                            try {
                                logger.info("Analyzing file for subtitle burn-in: ${videoFile.name}")
                                val analysisResult = dependencies.mediaAnalyser.analyse(videoFile)
                                dependencies.videoSubtitle.hardSubtitles(analysisResult, subtitleFile)
                                userNotifier.showInfo(
                                    messages.getString("legendas_adicionadas_sucesso")
                                )
                            } catch (e: OperationCancelledException) {
                                throw e
                            } catch (e: Exception) {
                                logger.error("Error adding subtitles to ${videoFile.name}.", e)
                                userNotifier.showError(
                                    "${messages.getString("erro_adicionar_legendas")}\n${e.message}"
                                )
                            }
                        } else {
                            userNotifier.noFreeSpace()
                        }
                    }

                    MenuOption.AUDIO_ADJUSTMENT -> {
                        val selectedFiles = fileSelector.selectVideoFiles(ignoreSize = true)
                        logger.info(
                            "Audio adjustment option selected for files: ${selectedFiles.joinToString { it.name }}"
                        )
                        val requiredSpace = RequiredSpaceEstimator.audioAdjustment(selectedFiles)

                        if (hasEnoughSpace(requiredSpace, selectedFiles)) {
                            try {
                                selectedFiles.forEach { file ->
                                    logger.info("Analyzing file for audio adjustment: ${file.name}")
                                    val analysisResult = dependencies.mediaAnalyser.analyse(file)
                                    dependencies.audioAdjustment.adjustAudio(analysisResult)
                                }
                                userNotifier.showInfo(messages.getString("audio_ajustado_sucesso"))
                            } catch (e: OperationCancelledException) {
                                throw e
                            } catch (e: Exception) {
                                logger.error("Error adjusting audio.", e)
                                userNotifier.showError(
                                    "${messages.getString("erro_ajustar_audio")}\n${e.message}"
                                )
                            }
                        } else {
                            userNotifier.noFreeSpace()
                        }
                    }

                    MenuOption.RECODE -> {
                        val selectedFiles = fileSelector.selectVideoFiles(ignoreSize = true)
                        logger.info(
                            "Recode option selected for files: ${selectedFiles.joinToString { it.name }}"
                        )

                        if (hasEnoughSpace(RequiredSpaceEstimator.recode(selectedFiles), selectedFiles)) {
                            try {
                                val expectedSize = userNotifier.expectedSize()

                                selectedFiles.forEach { selectedFile ->
                                    logger.info("Analyzing file for recode: ${selectedFile.name}")
                                    val analysisResult =
                                        dependencies.mediaAnalyser.analyse(selectedFile)
                                    dependencies.fileRecoder.recodeFile(analysisResult, expectedSize)
                                }
                            } catch (e: OperationCancelledException) {
                                throw e
                            } catch (e: Exception) {
                                logger.error("Error re-encoding file.", e)
                                userNotifier.showError(
                                    "${messages.getString("erro_reencodar")}\n${e.message}"
                                )
                            }
                        } else {
                            userNotifier.noFreeSpace()
                        }
                    }

                    MenuOption.CHANGE_EXTENSION -> {
                        try {
                            fileSelector.selectVideoFiles(true).forEach { file ->
                                logger.info("Change extension option selected for file: ${file.name}")
                                if (!dependencies.changeExtension.changeExtension(file)) {
                                    userNotifier.showError("${file.name} != .mp4")
                                }
                            }
                        } catch (e: OperationCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            logger.error("Error changing extension.", e)
                            userNotifier.showError(
                                "${messages.getString("erro_extension")}\n${e.message}"
                            )
                        }
                    }

                    MenuOption.QUALITY_CALCULATION -> {
                        try {
                            var originalVideo: File
                            var distortedVideo: File
                            do {
                                originalVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
                                distortedVideo =
                                    fileSelector.selectVideoFiles(ignoreSize = true).first()
                            } while (originalVideo.length() == 0L || distortedVideo.length() == 0L)
                            logger.info(
                                "Quality calculation option selected for original: ${originalVideo.name} and distorted: ${distortedVideo.name}"
                            )

                            val qualityResult =
                                dependencies.qualityCalculator.calculateComparison(
                                    originalVideo,
                                    distortedVideo
                                )

                            userNotifier.showInfo(qualityResult)
                        } catch (e: OperationCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            logger.error("Error calculating quality.", e)
                            userNotifier.showError(
                                "${messages.getString("erro_quality_calculator")}\n${e.message}"
                            )
                        }
                    }

                    MenuOption.CONVERT_TO_MP4 -> {
                        try {
                            val videoFiles: List<File> =
                                fileSelector.selectVideoFiles(many = true, ignoreSize = true)
                            logger.info(
                                "Convert to MP4 option selected for files: ${videoFiles.joinToString { it.name }}"
                            )

                            if (!hasEnoughSpace(RequiredSpaceEstimator.convertToMp4(videoFiles), videoFiles)) {
                                userNotifier.noFreeSpace()
                                continue
                            }

                            videoFiles.forEach { dependencies.converterMp4.convertToMp4(it) }

                            userNotifier.showInfo(messages.getString("converter_concluido"))
                        } catch (e: OperationCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            logger.error("Error converting to MP4.", e)
                            userNotifier.showError(
                                "${messages.getString("erro_converter")}\n${e.message}"
                            )
                        }
                    }

                    MenuOption.DOVI_TO_HDR10PLUS -> {
                        try {
                            dependencies.doviToHdr10Plus.verifyDependencies(userNotifier)

                            val videoFiles: List<File> =
                                fileSelector.selectVideoFiles(many = true, ignoreSize = true)
                            logger.info(
                                "DoVi to HDR10+ option selected for files: ${videoFiles.joinToString { it.name }}"
                            )

                            if (!hasEnoughSpace(RequiredSpaceEstimator.hdrConversion(videoFiles), videoFiles)) {
                                userNotifier.noFreeSpace()
                                continue
                            }

                            videoFiles.forEach { file ->
                                logger.info("Analyzing file for DoVi to HDR10+: ${file.name}")
                                val hdrType = dependencies.hdrDetector.detectHdrType(file)

                                if (hdrType != video.reencode.hdr.HdrType.DOLBY_VISION) {
                                    logger.warn(
                                        "File ${file.name} is not Dolby Vision. Found: ${hdrType}. Skipping."
                                    )
                                    userNotifier.showError(
                                        "O arquivo ${file.name} não contém metadados Dolby Vision. Ignorando."
                                    )
                                } else {
                                    try {
                                        dependencies.doviToHdr10Plus.convert(
                                            file,
                                            userNotifier,
                                            messages
                                        )
                                    } catch (e: OperationCancelledException) {
                                        throw e
                                    } catch (e: Exception) {
                                        logger.error(
                                            "Error converting DoVi to HDR10+ for ${file.name}",
                                            e
                                        )
                                        userNotifier.showError(
                                            "${messages.getString("erro_converter_dovi")}\n${e.message}"
                                        )
                                    }
                                }
                            }
                        } catch (e: OperationCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            logger.error("Error in DoVi to HDR10+ processing.", e)
                            userNotifier.showError(
                                "${messages.getString("erro_converter_dovi")}\n${e.message}"
                            )
                        }
                    }

                    MenuOption.DOVI_TO_HDR10PLUS_DYNAMIC -> {
                        try {
                            dependencies.doviToHdr10PlusDynamic.verifyDependencies(userNotifier)

                            val videoFiles: List<File> =
                                fileSelector.selectVideoFiles(many = true, ignoreSize = true)
                            logger.info(
                                "DoVi to HDR10+ Dynamic option selected for files: ${videoFiles.joinToString { it.name }}"
                            )

                            if (!hasEnoughSpace(RequiredSpaceEstimator.hdrConversion(videoFiles), videoFiles)) {
                                userNotifier.noFreeSpace()
                                continue
                            }

                            videoFiles.forEach { file ->
                                logger.info("Analyzing file for DoVi to HDR10+ Dynamic: ${file.name}")
                                val hdrType = dependencies.hdrDetector.detectHdrType(file)

                                if (hdrType != video.reencode.hdr.HdrType.DOLBY_VISION) {
                                    logger.warn(
                                        "File ${file.name} is not Dolby Vision. Found: ${hdrType}. Skipping."
                                    )
                                    userNotifier.showError(
                                        "O arquivo ${file.name} não contém metadados Dolby Vision. Ignorando."
                                    )
                                } else {
                                    try {
                                        dependencies.doviToHdr10PlusDynamic.convert(
                                            file,
                                            userNotifier,
                                            messages
                                        )
                                    } catch (e: OperationCancelledException) {
                                        throw e
                                    } catch (e: Exception) {
                                        logger.error(
                                            "Error converting DoVi to HDR10+ Dynamic for ${file.name}",
                                            e
                                        )
                                        userNotifier.showError(
                                            "${messages.getString("erro_converter_dovi")}\n${e.message}"
                                        )
                                    }
                                }
                            }
                        } catch (e: OperationCancelledException) {
                            throw e
                        } catch (e: Exception) {
                            logger.error("Error in DoVi to HDR10+ Dynamic processing.", e)
                            userNotifier.showError(
                                "${messages.getString("erro_converter_dovi")}\n${e.message}"
                            )
                        }
                    }

                    else -> {
                        logger.warn("Invalid option selected: $option")
                        userNotifier.showError(messages.getString("opcao_invalida"))
                    }
                }
            } catch (e: OperationCancelledException) {
                logger.info("Operation cancelled by user: {}", e.message)
                continue
            }
        }
    } catch (e: Exception) {
        logger.error("An unhandled exception occurred in main.", e)
        userNotifier.showError("${messages.getString("desfecho")}\n${e.message}")
    }
}

private fun hasEnoughSpace(requiredSpaceBytes: Long, files: Collection<File>): Boolean {
    return requiredSpaceBytes <= OutputPathResolver.minimumUsableSpace(files)
}
