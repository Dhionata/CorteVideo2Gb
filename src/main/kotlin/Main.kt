import data.Message
import ffmpeg.FfmpegJoin
import ffmpeg.FfmpegProcessor
import ffmpeg.FfmpegVideoLegend
import ffprobe.FfprobeAudioMerger
import interfaces.AudioMerger
import interfaces.Join
import interfaces.Processor
import interfaces.VideoLegend
import ui.JFileChooserVideoFileSelector
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import ui.interfaces.VideoFileSelector
import java.io.File
import java.util.ResourceBundle

fun main() {
    val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector()
    val userNotifier: UserNotifier = JOptionPaneUserNotifier()
    val messages: ResourceBundle = Message().messages

    try {
        do {
            val option = userNotifier.option()
            when (option) {
                0 -> {
                    val processor: Processor = FfmpegProcessor()
                    val selectedFiles = fileSelector.selectVideoFiles(true)
                    val requiredSpace = selectedFiles.sumOf { it.length() } * 2
                    if (requiredSpace < File("/").freeSpace) {
                        selectedFiles.forEach { processor.processVideo(it) }
                        userNotifier.showInfo(messages.getString("corte_concluido"))
                    } else {
                        userNotifier.noFreeSpace()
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
                                audioMerger.merge(file1, file2)
                            }
                        }
                        userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                2 -> {
                    val join: Join = FfmpegJoin()
                    val selectedFiles = fileSelector.selectVideoFiles(true)
                    join.joinFiles(selectedFiles)
                }

                3 -> {
                    val selectedFiles = fileSelector.selectVideoFiles(true)
                    val requiredSpace = selectedFiles.sumOf { it.length() }
                    if (requiredSpace < File("/").freeSpace) {
                        val videoLegend: VideoLegend = FfmpegVideoLegend()
                        when (selectedFiles.size) {
                            1 -> {
                                val file2 = fileSelector.selectVideoFiles().first()
                                val videoFile =
                                    if (selectedFiles.first().extension != "srt") selectedFiles.first() else file2
                                val subtitleFile = if (file2.extension == "srt") file2 else selectedFiles.first()
                                videoLegend.buildAndRunCommand(videoFile, subtitleFile)
                            }

                            else -> {
                                videoLegend.buildAndRunCommand(
                                    selectedFiles.first { it.extension != "srt" },
                                    selectedFiles.first { it.extension == "srt" }
                                )
                            }
                        }
                    } else {
                        userNotifier.noFreeSpace()
                    }
                }

                else -> userNotifier.showError(messages.getString("opcao_invalida"))
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        userNotifier.showError("${messages.getString("desfecho")}\n${e.message}")
    }
}
