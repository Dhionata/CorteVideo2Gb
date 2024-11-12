import data.Message
import ffmpeg.FfmpegAudioAdjustment
import ffmpeg.FfmpegJoin
import ffmpeg.FfmpegProcessor
import ffmpeg.FfmpegVideoSubtitle
import ffprobe.FfprobeAudioMerger
import interfaces.AudioAdjustment
import interfaces.AudioMerger
import interfaces.Join
import interfaces.Processor
import interfaces.VideoSubtitle
import ui.JFileChooserVideoFileSelector
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import ui.interfaces.VideoFileSelector
import java.io.File
import java.util.ResourceBundle
import kotlin.system.exitProcess

fun main() {
    val userNotifier: UserNotifier = JOptionPaneUserNotifier()

    val exitCode = try {
        ProcessBuilder("ffmpeg", "-version")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
            .waitFor()
    } catch (e: Exception) {
        userNotifier.showError("${e.message}")
        -1
    }

    val messages: ResourceBundle = Message().messages

    if (exitCode != 0) {
        userNotifier.showError(messages.getString("Ffmpeg_nao_instalado"))
        exitProcess(-22)
    }

    val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector()

    try {
        do {
            val option = userNotifier.option()

            when (option) {
                0 -> {
                    val processor: Processor = FfmpegProcessor()

                    val selectedFiles = fileSelector.selectVideoFiles(true)

                    val requiredSpace = selectedFiles.sumOf { it.length() } * 2

                    if (requiredSpace < File("/").freeSpace) {
                        selectedFiles.forEach { file ->
                            try {
                                processor.processVideo(file)
                            } catch (e: Exception) {
                                userNotifier.showError("${messages.getString("erro_processar_arquivo")}\n${e.message}")
                            }
                        }
                        userNotifier.showInfo(messages.getString("corte_concluido"))
                    } else {
                        userNotifier.showWarning(messages.getString("sem_espaco_livre"))
                    }
                }

                1 -> {
                    val audioMerger: AudioMerger = FfprobeAudioMerger()

                    val selectedFile1 = fileSelector.selectVideoFiles()
                    val selectedFile2 = fileSelector.selectVideoFiles()

                    val requiredSpace = (selectedFile1.sumOf { it.length() } + selectedFile2.sumOf { it.length() })

                    if (requiredSpace < File("/").freeSpace) {
                        selectedFile1.forEach { file1 ->
                            selectedFile2.forEach { file2 ->
                                try {
                                    audioMerger.merge(file1, file2)
                                } catch (e: Exception) {
                                    userNotifier.showError("${messages.getString("erro_mesclar_arquivos")}\n${e.message}")
                                }
                            }
                        }
                        userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                2 -> {
                    val join: Join = FfmpegJoin()

                    val selectedFiles = fileSelector.selectVideoFiles(true, true)

                    val requiredSpace = selectedFiles.sumOf { it.length() } * 3

                    if (requiredSpace < File("/").freeSpace) {
                        try {
                            join.joinFiles(selectedFiles)
                            userNotifier.showInfo(messages.getString("arquivos_unidos_sucesso"))
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_unir_arquivos")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                3 -> {
                    val selectedFiles = fileSelector.selectVideoFiles(true, true)

                    val requiredSpace = selectedFiles.sumOf { it.length() }

                    if (requiredSpace < File("/").freeSpace) {

                        val videoSubtitle: VideoSubtitle = FfmpegVideoSubtitle()

                        try {
                            when (selectedFiles.size) {
                                1 -> {
                                    val file2 = fileSelector.selectVideoFiles().first()
                                    val videoFile = if (selectedFiles.first().extension.lowercase() != "srt") selectedFiles.first() else file2
                                    val subtitleFile = if (file2.extension.lowercase() == "srt") file2 else selectedFiles.first()

                                    videoSubtitle.buildAndRunCommand(videoFile, subtitleFile)
                                }

                                else -> {
                                    videoSubtitle.buildAndRunCommand(
                                        selectedFiles.first { it.extension.lowercase() != "srt" },
                                        selectedFiles.first { it.extension.lowercase() == "srt" }
                                    )
                                }
                            }
                            userNotifier.showInfo(messages.getString("legendas_adicionadas_sucesso"))
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_adicionar_legendas")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                4 -> {
                    val selectedFile = fileSelector.selectVideoFiles(ignoreSize = true)
                    val requiredSpace = selectedFile.size * 2

                    if (requiredSpace < File("/").freeSpace) {
                        val audioAdjustment: AudioAdjustment = FfmpegAudioAdjustment()

                        try {
                            audioAdjustment.audioAdjustment(selectedFile.first())
                        } catch (e: Exception) {
                            userNotifier.showError("${messages.getString("erro_ajustar_audio")}\n${e.message}")
                        }
                    } else {
                        userNotifier.noFreeSpace()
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
