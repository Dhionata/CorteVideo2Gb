import data.Message
import ffmpeg.FfmpegProcessor
import ffprobe.FfprobeAudioMerger
import interfaces.AudioMerger
import interfaces.Processor
import ui.JFileChooserVideoFileSelector
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import ui.interfaces.VideoFileSelector
import java.io.File

fun main() {
    val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector()
    val processor: Processor = FfmpegProcessor()
    val userNotifier: UserNotifier = JOptionPaneUserNotifier()
    val audioMerger: AudioMerger = FfprobeAudioMerger()
    val messages = Message().messages

    try {
        do {
            val option = userNotifier.divideOrMerge()
            if (option == 0) {
                val selectedFile = fileSelector.selectVideoFile(true)
                if (selectedFile.length() * 2 < File("/").freeSpace) {
                    processor.processVideo(selectedFile)
                    userNotifier.showInfo(messages.getString("corte_concluido"))
                } else {
                    userNotifier.noFreeSpace()
                }

            } else if (option == 1) {
                val selectedFile1 = fileSelector.selectVideoFile()
                val selectedFile2 = fileSelector.selectVideoFile()
                if ((selectedFile1.length() + selectedFile2.length()) < File("/").freeSpace) {
                    audioMerger.merge(selectedFile1, selectedFile2)
                    userNotifier.showInfo(messages.getString("mesclagem_concluida"))
                } else {
                    userNotifier.noFreeSpace()
                }
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        userNotifier.showError(messages.getString("desfecho") + "\n$e")
    }
}
