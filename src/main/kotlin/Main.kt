import audio.adjust.AudioAdjustment
import audio.adjust.FfmpegAudioAdjustment
import cut.Cutter
import cut.FfmpegCutter
import data.Message
import dependencies.manager.DependencyManager
import join.FfmpegJoin
import join.Join
import merge.AudioMerger
import merge.FfprobeAudioMerger
import mp4.extension.ChangeExtension
import mp4.extension.ChangeExtensionDefault
import ui.fileSelector.JFileChooserVideoFileSelector
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.quality.QualityCalculator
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
        DependencyManager().checkAndInstallDependencies()

        val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector()

        do {
            val option = userNotifier.option()

            when (option) {
                0 -> {
                    val cutter: Cutter = FfmpegCutter()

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
                    val audioMerger: AudioMerger = FfprobeAudioMerger()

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
                    val join: Join = FfmpegJoin()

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
                        val videoSubtitle: VideoSubtitle = FfmpegVideoSubtitle()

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
                        val audioAdjustment: AudioAdjustment = FfmpegAudioAdjustment()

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
                        val fileReencoder: FileReencoder = FfmpegFileReencoder()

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
                        val qualityCalculator = QualityCalculator().calculateComparison()
                        userNotifier.showInfo(qualityCalculator)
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
