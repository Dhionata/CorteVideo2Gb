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

    try {
        do {
            val option = userNotifier.divideOrMerge()
            if (option == 0) {
                val selectedFile = fileSelector.selectFile()
                if (selectedFile.length() * 2 < File("/").freeSpace) {
                    processor.processVideo(selectedFile)
                    userNotifier.showInfo("Processo de corte concluído com sucesso!")
                } else {
                    userNotifier.noFreeSpace()
                }

            } else if (option == 1) {
                val selectedFile1 = fileSelector.selectFile()
                val selectedFile2 = fileSelector.selectFile()
                if ((selectedFile1.length() + selectedFile2.length()) < File("/").freeSpace) {
                    audioMerger.merge(selectedFile1, selectedFile2)
                    userNotifier.showInfo("Processo de mesclagem concluído com sucesso!")
                } else {
                    userNotifier.noFreeSpace()
                }
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        userNotifier.showError("Programa teve o seguinte desfecho\n$e")
    }
}
