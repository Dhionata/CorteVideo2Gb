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
import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import dependencies.installer.ProgramInstaller
import dependencies.installer.WingetProgramInstaller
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
import video.codecs.Codecs
import video.codecs.FfmpegCodecs
import video.codecs.FfmpegVideoCodec
import video.codecs.VideoCodec
import video.quality.QualityCalculator
import video.quality.QualityCalculatorDefault
import video.reencode.FfmpegFileReencoder
import video.reencode.FileReencoder
import video.subtitle.FfmpegVideoSubtitle
import video.subtitle.VideoSubtitle
import java.io.File
import java.util.*

fun main() {
    val userNotifier: UserNotifier = JOptionPaneUserNotifier()
    val messages: ResourceBundle = Message().messages

    try {
        val programChecker: ProgramChecker = DefaultProgramChecker()
        val programInstaller: ProgramInstaller = WingetProgramInstaller()

        val timeCalculator: TimeCalculator = DefaultTimeCalculator()

        val streamsImplementations = setOf(
            FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
        )

        val progress: Progress = ProgressDefault(timeCalculator)

        val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)

        DependencyManager(programChecker, programInstaller, userNotifier).checkAndInstallDependencies(commandRunner)

        val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector()

        do {
            val option = userNotifier.option()

            when (option) {
                0 -> {
                    val timeCalculator: TimeCalculator = DefaultTimeCalculator()
                    val codecs: Codecs = FfmpegCodecs()
                    val fileUtilities: FileUtilities = FileUtilitiesDefault()

                    val progress: Progress = ProgressDefault(timeCalculator)

                    val streamsImplementations: Set<Streams> = setOf(
                        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                    )
                    val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)
                    val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)
                    val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)
                    val videoCodec: VideoCodec = FfmpegVideoCodec(commandRunner, fileUtilities, codecs, userNotifier, audioStreamToFlac)
                    val converterMp4: ConverterMp4 = FfmpegConverterMp4(commandRunner, audioStreamToFlac, videoCodec, fileUtilities, streamsImplementations)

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
                    val timeCalculator: TimeCalculator = DefaultTimeCalculator()
                    val streamsImplementations: Set<Streams> = setOf(
                        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                    )
                    val fileUtilities: FileUtilities = FileUtilitiesDefault()
                    val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, ProgressDefault(timeCalculator))
                    val audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(fileUtilities, commandRunner, streamsImplementations)

                    val audioMerger: AudioMerger = FfprobeAudioMerger(streamsImplementations, audioStreamToFlac, userNotifier, commandRunner)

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
                    val fileUtilities: FileUtilities = FileUtilitiesDefault()

                    val timeCalculator: TimeCalculator = DefaultTimeCalculator()
                    val streamsImplementations = setOf(
                        FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                    )

                    val progress: Progress = ProgressDefault(timeCalculator)

                    val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)
                    val join: Join = FfmpegJoin(commandRunner, fileUtilities)

                    try {
                        val selectedFiles = fileSelector.selectVideoFiles(true, true)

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
                    val selectedFiles = fileSelector.selectVideoFiles(true, true)

                    val file2 = if (selectedFiles.size < 2) {
                        fileSelector.selectVideoFiles(ignoreSize = true).first()
                    } else {
                        selectedFiles[1]
                    }

                    val listOfLegendsExtensions = listOf<String>("srt", "ass")
                    val videoFile = if (selectedFiles.first().extension.lowercase() !in listOfLegendsExtensions) selectedFiles.first() else file2
                    val subtitleFile = if (file2.extension.lowercase() in listOfLegendsExtensions) file2 else selectedFiles.first()

                    val requiredSpace = videoFile.length() + subtitleFile.length()

                    if (requiredSpace < File("/").freeSpace) {
                        val fileUtilities: FileUtilities = FileUtilitiesDefault()
                        val timeCalculator: TimeCalculator = DefaultTimeCalculator()
                        val streamsImplementations: Set<Streams> = setOf(
                            FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                        )
                        val codecs: Codecs = FfmpegCodecs()
                        val progress: Progress = ProgressDefault(timeCalculator)
                        val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)

                        val videoSubtitle: VideoSubtitle = FfmpegVideoSubtitle(commandRunner, fileUtilities, codecs, userNotifier, streamsImplementations)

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

                        val timeCalculator: TimeCalculator = DefaultTimeCalculator()

                        val streamsImplementations = setOf(
                            FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                        )

                        val progress: Progress = ProgressDefault(timeCalculator)
                        val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)
                        val fileUtilities: FileUtilities = FileUtilitiesDefault()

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
                    val selectedFile = fileSelector.selectVideoFiles(ignoreSize = true).first()

                    if (selectedFile.length() < File("/").freeSpace) {
                        val fileUtilities: FileUtilities = FileUtilitiesDefault()
                        val codecs: Codecs = FfmpegCodecs()

                        val timeCalculator: TimeCalculator = DefaultTimeCalculator()

                        val streamsImplementations: Set<Streams> = setOf(
                            FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                        )

                        val progress: Progress = ProgressDefault(timeCalculator)

                        val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)

                        val fileReencoder: FileReencoder = FfmpegFileReencoder(codecs, userNotifier, streamsImplementations, commandRunner, fileUtilities)

                        try {
                            var expectedSize: Double? = null
                            expectedSize = userNotifier.expectedSize()

                            fileReencoder.reencodeFile(selectedFile, expectedSize)
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_reencodar")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                6 -> {
                    val selectedFiles = fileSelector.selectVideoFiles(true)

                    try {
                        val changeExtension: ChangeExtension = ChangeExtensionDefault()

                        selectedFiles.forEach { file ->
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
                        val videoFileSelector: VideoFileSelector = JFileChooserVideoFileSelector()
                        val timeCalculator: TimeCalculator = DefaultTimeCalculator()

                        val streamsImplementations = setOf(
                            FfprobeStreams(timeCalculator), MediainfoStreams(timeCalculator)
                        )

                        val progress: Progress = ProgressDefault(timeCalculator)

                        val commandRunner: CommandRunner = CommandRunnerDefault(streamsImplementations, progress)

                        val qualityCalculator: QualityCalculator = QualityCalculatorDefault(videoFileSelector, commandRunner, userNotifier)
                        val qualityResult = qualityCalculator.calculateComparison()

                        userNotifier.showInfo(qualityResult)
                    } catch (e: Exception) {
                        userNotifier.showError("${messages.getString("erro_quality_calculator")}\n${e.message}")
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
