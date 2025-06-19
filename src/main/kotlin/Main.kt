import audio.adjust.AudioAdjustment
import audio.adjust.FfmpegAudioAdjustment
import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import cut.Cutter
import cut.FfmpegCutter
import data.Message
import data.bitrate.BitRateCalculator
import data.bitrate.FfprobeBitrateCalculator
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
import join.FfmpegJoin
import join.Join
import merge.AudioMerger
import merge.FfprobeAudioMerger
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import mp4.extension.ChangeExtension
import mp4.extension.ChangeExtensionDefault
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
import java.io.File
import java.util.*

fun main() {
    val messages: ResourceBundle = Message().messages
    val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)

    try {
        val programChecker: ProgramChecker = DefaultProgramChecker()
        val programInstaller: ProgramInstaller = WingetProgramInstaller()

        val timeCalculator: TimeCalculator = DefaultTimeCalculator()

        val streamsImplementations: Set<Streams> = setOf(
            FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
        )

        val progress: Progress = ProgressDefault(timeCalculator, messages)

        val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress, timeCalculator)

        val dependencyManager: DependencyManager = DefaultDependencyManager(programChecker, programInstaller, userNotifier, messages)

        dependencyManager.checkAndInstallDependencies(commandRunner)

        val fileUtilities: FileUtilities = FileUtilitiesDefault()

        val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector(userNotifier, fileUtilities, messages)

        do {
            val option = userNotifier.option()

            when (option) {
                0 -> {
                    val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)

                    val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)
                    val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
                    val videoFlacCombiner: VideoFlacCombiner = FfmpegVideoFlacCombiner(commandRunner, fileUtilities, codecsProvider, userNotifier, audioStreamToFlac)
                    val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoFlacCombiner, fileUtilities, streamsImplementations)

                    val cutter: Cutter = FfmpegCutter(bitRateCalculator, timeCalculator, converterMp4, commandRunner, fileUtilities)

                    val selectedFiles = fileSelector.selectVideoFiles(true)

                    val requiredSpace = selectedFiles.sumOf { it.length() } * 2

                    if (requiredSpace < File("/").freeSpace) {
                        selectedFiles.forEach { file ->
                            try {
                                cutter.cut(file)
                                userNotifier.showInfo(messages.getString("corte_concluido"))
                            } catch (e: Exception) {
                                userNotifier.showError("${messages.getString("erro_processar_arquivo")}\n${e.message}")
                            }
                        }
                    } else {
                        userNotifier.showWarning(messages.getString("sem_espaco_livre"))
                    }
                }

                1 -> {
                    val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)

                    val audioMerger: AudioMerger = FfprobeAudioMerger(streamsImplementations, audioStreamToFlac, userNotifier, commandRunner, fileUtilities)

                    val selectedFile1 = fileSelector.selectVideoFiles(ignoreSize = true)
                    val selectedFile2 = fileSelector.selectVideoFiles(ignoreSize = true)

                    val requiredSpace = (selectedFile1.sumOf { it.length() } + selectedFile2.sumOf { it.length() })

                    if (requiredSpace < File("/").freeSpace) {
                        selectedFile1.forEach { file1 ->
                            selectedFile2.forEach { file2 ->
                                try {
                                    audioMerger.merge(file1, file2)
                                    userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                                } catch (e: Exception) {
                                    userNotifier.showError("${messages.getString("erro_mesclar_arquivos")}\n${e.message}")
                                }
                            }
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                2 -> {
                    val join: Join = FfmpegJoin(commandRunner, fileUtilities)

                    try {
                        val selectedFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)

                        if (selectedFiles.size < 2) throw IllegalArgumentException(messages.getString("selecione_mais_de_dois_arquivos_para_unir"))

                        val requiredSpace = selectedFiles.sumOf { it.length() } * 3

                        if (requiredSpace < File("/").freeSpace) {
                            join.joinFiles(selectedFiles)
                            userNotifier.showInfo(messages.getString("arquivos_unidos_sucesso"))
                        } else {
                            userNotifier.noFreeSpace()
                        }
                    } catch (e: Exception) {
                        userNotifier.showError("${messages.getString("erro_unir_arquivos")}\n${e.message}")
                    }
                }

                3 -> {
                    val selectedFiles = fileSelector.selectVideoFiles(many = true, ignoreSize = true)

                    val file2 = if (selectedFiles.size < 2) {
                        fileSelector.selectVideoFiles(ignoreSize = true).first()
                    } else {
                        selectedFiles[1]
                    }

                    val listOfLegendsExtensions = listOf("srt", "ass")
                    val videoFile = if (selectedFiles.first().extension.lowercase() !in listOfLegendsExtensions) selectedFiles.first() else file2
                    val subtitleFile = if (file2.extension.lowercase() in listOfLegendsExtensions) file2 else selectedFiles.first()

                    val requiredSpace = videoFile.length() + subtitleFile.length()

                    if (requiredSpace < File("/").freeSpace) {
                        val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
                        val videoSubtitle: VideoSubtitle = FfmpegVideoSubtitle(commandRunner, fileUtilities, codecsProvider, userNotifier, streamsImplementations)

                        try {
                            videoSubtitle.hardSubtitles(videoFile, subtitleFile)
                            userNotifier.showInfo(messages.getString("legendas_adicionadas_sucesso"))
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_adicionar_legendas")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                4 -> {
                    val selectedFiles = fileSelector.selectVideoFiles(ignoreSize = true)
                    val requiredSpace = selectedFiles.size * 2

                    if (requiredSpace < File("/").freeSpace) {

                        val audioAdjustment: AudioAdjustment = FfmpegAudioAdjustment(userNotifier, commandRunner, fileUtilities, streamsImplementations, messages)

                        try {
                            selectedFiles.forEach { file -> audioAdjustment.adjustAudio(file) }
                            userNotifier.showInfo(messages.getString("audio_ajustado_sucesso"))
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_ajustar_audio")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                5 -> {
                    val selectedFiles = fileSelector.selectVideoFiles(ignoreSize = true)

                    if (selectedFiles.sumOf { it.length() } < File("/").freeSpace) {
                        val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
                        val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)

                        val fileRecoder: FileRecoder = FfmpegFileRecoder(codecsProvider, userNotifier, streamsImplementations, commandRunner, fileUtilities, bitRateCalculator)

                        try {
                            val expectedSize = userNotifier.expectedSize()

                            selectedFiles.forEach { selectedFile ->
                                fileRecoder.recodeFile(selectedFile, expectedSize)
                            }
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_reencodar")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                6 -> {
                    try {
                        val changeExtension: ChangeExtension = ChangeExtensionDefault()

                        fileSelector.selectVideoFiles(true).forEach { file ->
                            if (!changeExtension.changeExtension(file)) {
                                userNotifier.showError("${file.name} != .mp4")
                            }
                        }
                    } catch (e: Exception) {
                        userNotifier.showError("${messages.getString("erro_extension")}\n${e.message}")
                    }
                }

                7 -> {
                    try {
                        var originalVideo: File
                        var distortedVideo: File
                        do {
                            originalVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
                            distortedVideo = fileSelector.selectVideoFiles(ignoreSize = true).first()
                        } while (originalVideo.length() == 0L || distortedVideo.length() == 0L)

                        val qualityCalculator: QualityCalculator = QualityCalculatorDefault(commandRunner, userNotifier)
                        val qualityResult = qualityCalculator.calculateComparison(originalVideo, distortedVideo)

                        userNotifier.showInfo(qualityResult)
                    } catch (e: Exception) {
                        userNotifier.showError("${messages.getString("erro_quality_calculator")}\n${e.message}")
                    }
                }

                8 -> {
                    try {
                        val videoFiles: List<File> = fileSelector.selectVideoFiles(many = true, ignoreSize = true)

                        val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
                        val codecsProvider: CodecsProvider = FfmpegCodecsProvider(commandRunner)
                        val videoFlacCombiner: VideoFlacCombiner = FfmpegVideoFlacCombiner(commandRunner, fileUtilities, codecsProvider, userNotifier, audioStreamToFlac)
                        val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoFlacCombiner, fileUtilities, streamsImplementations)

                        videoFiles.forEach {
                            converterMp4.convertToMp4(it)
                        }

                        userNotifier.showInfo(messages.getString("converter_concluido"))
                    } catch (e: Exception) {
                        userNotifier.showError("${messages.getString("erro_converter")}\n${e.message}")
                    }
                }

                else -> {
                    userNotifier.showError(messages.getString("opcao_invalida"))
                }
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        userNotifier.showError("${messages.getString("desfecho")}\n${e.message}")
    }
}
