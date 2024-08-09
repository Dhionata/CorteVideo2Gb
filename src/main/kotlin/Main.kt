import data.Message
import ffmpeg.FfmpegJoin
import ffmpeg.FfmpegProcessor
import ffprobe.FfprobeAudioMerger
import interfaces.AudioMerger
import interfaces.Join
import interfaces.Processor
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
            val option = userNotifier.divideOrMerge()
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
                                file1,
                                file2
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
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        userNotifier.showError(messages.getString("desfecho") + "\n$e")
    }
}
