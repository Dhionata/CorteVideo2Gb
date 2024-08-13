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
            if (option == 0) {
                val processor: Processor = FfmpegProcessor()
                val selectedFiles: List<File> = fileSelector.selectVideoFiles(true)
                if (selectedFiles.sumOf { it.length() } * 2 < File("/").freeSpace) {
                    selectedFiles.forEach {
                        processor.processVideo(it)
                    }
                    userNotifier.showInfo(messages.getString("corte_concluido"))
                } else {
                    userNotifier.noFreeSpace()
                }
            } else if (option == 1) {
                val audioMerger: AudioMerger = FfprobeAudioMerger()
                val selectedFile1: List<File> = fileSelector.selectVideoFiles()
                val selectedFile2: List<File> = fileSelector.selectVideoFiles()
                if ((selectedFile1.sumOf { it.length() } + selectedFile2.sumOf { it.length() }) < File("/").freeSpace) {
                    selectedFile1.forEach { file1 ->
                        selectedFile2.forEach { file2 ->
                            audioMerger.merge(
                                file1, file2
                            )
                        }
                    }
                    userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                } else {
                    userNotifier.noFreeSpace()
                }
            } else if (option == 2) {
                val join: Join = FfmpegJoin()
                val selectedFiles: List<File> = fileSelector.selectVideoFiles(true)
                join.joinFiles(selectedFiles)
            } else if (option == 3) {
                val selectedFiles: List<File> = fileSelector.selectVideoFiles(true)
                if (selectedFiles.sumOf { it.length() } < File("/").freeSpace) {
                    val videoLegend: VideoLegend = FfmpegVideoLegend()
                    if (selectedFiles.size > 1) {
                        videoLegend.buildAndRunCommand(
                            selectedFiles.filterNot { it.extension == "srt" }.first(),
                            selectedFiles.filter { it.extension == "srt" }.first()
                        )
                    } else if (selectedFiles.size == 1) {
                        val file2 = fileSelector.selectVideoFiles()
                        videoLegend.buildAndRunCommand(
                            selectedFiles.first(),
                            file2.first()
                        )
                    }
                } else {
                    userNotifier.noFreeSpace()
                }
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        userNotifier.showError(messages.getString("desfecho") + "\n$e")
    }
}
