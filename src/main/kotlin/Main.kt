import audio.adjust.AudioAdjustment
import audio.adjust.FfmpegAudioAdjustment
import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import cut.Cutter
import cut.FfmpegCutter
import data.MediaAnalyser
import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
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
import join.FfmpegJoin
import join.Join
import merge.AudioMerger
import merge.FfprobeAudioMerger
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import mp4.extension.ChangeExtension
import mp4.extension.ChangeExtensionDefault
import org.slf4j.LoggerFactory
import ui.MenuOption
import ui.ThemeConfig
import ui.fileSelector.JFileChooserVideoFileSelector
import ui.fileSelector.VideoFileSelector
import ui.progress.Progress
import ui.progress.ProgressDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider
import video.combine.FfmpegVideoFlacCombiner
import video.combine.VideoFlacCombiner
import video.quality.QualityCalculator
import video.quality.QualityCalculatorDefault
import video.reencode.FfmpegFileRecoder
import video.reencode.FileRecoder
import video.subtitle.FfmpegVideoSubtitle
import video.subtitle.VideoSubtitle

fun main() {
    ThemeConfig.setup()
    val messages: ResourceBundle = Message().messages
    val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
    val logger = LoggerFactory.getLogger("Main")

    try {
        logger.info("Application starting.")
        val programChecker: ProgramChecker = DefaultProgramChecker()
        val programInstaller: ProgramInstaller = WingetProgramInstaller()

        val timeCalculator: TimeCalculator = DefaultTimeCalculator()

        val streamsImplementations: Set<Streams> = setOf(FfprobeStreams(), MediainfoStreams())

        val progress: Progress = ProgressDefault(timeCalculator, messages)

        val commandRunner: CommandRunner = CommandRunnerDefault(progress)

        val dependencyManager: DependencyManager =
                DefaultDependencyManager(programChecker, programInstaller, userNotifier, messages)

        dependencyManager.checkAndInstallDependencies(commandRunner)

        val fileUtilities: FileUtilities = FileUtilitiesDefault()

        val fileSelector: VideoFileSelector =
                JFileChooserVideoFileSelector(userNotifier, fileUtilities, messages)

        val mediaAnalyser = MediaAnalyser(streamsImplementations)
        val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
        val audioStreamToFlac: AudioStreamToFlac =
                FfmpegAudioStreamToFlac(fileUtilities, commandRunner)
        val videoFlacCombiner: VideoFlacCombiner =
                FfmpegVideoFlacCombiner(
                        commandRunner,
                        fileUtilities,
                        codecsProvider,
                        userNotifier,
                        audioStreamToFlac
                )
        val converterMp4: ConverterMp4 =
                FfmpegConverterMp4(
                        commandRunner,
                        audioStreamToFlac,
                        videoFlacCombiner,
                        fileUtilities,
                        mediaAnalyser
                )
        val cutter: Cutter =
                FfmpegCutter(timeCalculator, converterMp4, commandRunner, fileUtilities)

        val audioMerger: AudioMerger =
                FfprobeAudioMerger(
                        streamsImplementations,
                        audioStreamToFlac,
                        userNotifier,
                        commandRunner,
                        fileUtilities,
                        timeCalculator
                )
        val join: Join = FfmpegJoin(commandRunner, fileUtilities, codecsProvider, userNotifier)
        val videoSubtitle: VideoSubtitle =
                FfmpegVideoSubtitle(
                        commandRunner,
                        fileUtilities,
                        codecsProvider,
                        userNotifier,
                        streamsImplementations,
                        timeCalculator
                )
        val audioAdjustment: AudioAdjustment =
                FfmpegAudioAdjustment(
                        userNotifier,
                        commandRunner,
                        fileUtilities,
                        timeCalculator,
                        messages
                )
        val fileRecoder: FileRecoder =
                FfmpegFileRecoder(
                        codecsProvider,
                        userNotifier,
                        commandRunner,
                        fileUtilities,
                        timeCalculator
                )
        val changeExtension: ChangeExtension = ChangeExtensionDefault()
        val qualityCalculator: QualityCalculator =
                QualityCalculatorDefault(commandRunner, userNotifier)

        do {
            val option = userNotifier.option()
            logger.info("User selected option: $option")

            when (MenuOption.fromId(option)) {
                MenuOption.CUT -> {
                    val selectedFiles = fileSelector.selectVideoFiles(true)
                    logger.info(
                            "Cut option selected for files: ${selectedFiles.joinToString { it.name }}"
                    )

                    val requiredSpace = selectedFiles.sumOf { it.length() } * 2

                    if (requiredSpace < File("/").freeSpace) {
                        selectedFiles.forEach { file ->
                            try {
                                cutter.cut(file)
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
                            (selectedFile1.sumOf { it.length() } +
                                    selectedFile2.sumOf { it.length() })

                    if (requiredSpace < File("/").freeSpace) {
                        selectedFile1.forEach { file1 ->
                            selectedFile2.forEach { file2 ->
                                try {
                                    logger.info(
                                            "Analyzing files for merge: ${file1.name}, ${file2.name}"
                                    )
                                    val analysis1 = mediaAnalyser.analyse(file1)
                                    val analysis2 = mediaAnalyser.analyse(file2)
                                    audioMerger.merge(analysis1, analysis2)
                                    userNotifier.showInfo(messages.getString("mesclagem_concluida"))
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

                        val requiredSpace = selectedFiles.sumOf { it.length() } * 3

                        if (requiredSpace < File("/").freeSpace) {
                            logger.info("Analyzing ${selectedFiles.size} files before joining.")
                            val analysisResults = selectedFiles.map { mediaAnalyser.analyse(it) }
                            join.joinFiles(analysisResults)
                            userNotifier.showInfo(messages.getString("arquivos_unidos_sucesso"))
                        } else {
                            userNotifier.noFreeSpace()
                        }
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

                    val requiredSpace = videoFile.length() + subtitleFile.length()

                    if (requiredSpace < File("/").freeSpace) {
                        try {
                            logger.info("Analyzing file for subtitle burn-in: ${videoFile.name}")
                            val analysisResult = mediaAnalyser.analyse(videoFile)
                            videoSubtitle.hardSubtitles(analysisResult, subtitleFile)
                            userNotifier.showInfo(
                                    messages.getString("legendas_adicionadas_sucesso")
                            )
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
                    val requiredSpace = selectedFiles.size * 2

                    if (requiredSpace < File("/").freeSpace) {
                        try {
                            selectedFiles.forEach { file ->
                                logger.info("Analyzing file for audio adjustment: ${file.name}")
                                val analysisResult = mediaAnalyser.analyse(file)
                                audioAdjustment.adjustAudio(analysisResult)
                            }
                            userNotifier.showInfo(messages.getString("audio_ajustado_sucesso"))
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

                    if (selectedFiles.sumOf { it.length() } < File("/").freeSpace) {
                        try {
                            val expectedSize = userNotifier.expectedSize()

                            selectedFiles.forEach { selectedFile ->
                                logger.info("Analyzing file for recode: ${selectedFile.name}")
                                val analysisResult = mediaAnalyser.analyse(selectedFile)
                                fileRecoder.recodeFile(analysisResult, expectedSize)
                            }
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
                            if (!changeExtension.changeExtension(file)) {
                                userNotifier.showError("${file.name} != .mp4")
                            }
                        }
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
                                qualityCalculator.calculateComparison(originalVideo, distortedVideo)

                        userNotifier.showInfo(qualityResult)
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

                        videoFiles.forEach { converterMp4.convertToMp4(it) }

                        userNotifier.showInfo(messages.getString("converter_concluido"))
                    } catch (e: Exception) {
                        logger.error("Error converting to MP4.", e)
                        userNotifier.showError(
                                "${messages.getString("erro_converter")}\n${e.message}"
                        )
                    }
                }
                else -> {
                    logger.warn("Invalid option selected: $option")
                    userNotifier.showError(messages.getString("opcao_invalida"))
                }
            }
        } while (userNotifier.again())

        logger.info("Application shutting down.")
    } catch (e: Exception) {
        logger.error("An unhandled exception occurred in main.", e)
        userNotifier.showError("${messages.getString("desfecho")}\n${e.message}")
    }
}
