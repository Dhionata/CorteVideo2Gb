import ffmpeg.FfmpegProcessorImp
import ffprobe.FfprobeAudioMerger
import interfaces.AudioMerger
import interfaces.FfmpegProcessor
import interfaces.VideoFileSelector
import ui.JFileChooserVideoFileSelector
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import javax.swing.UIManager

fun main() {
    try {
        val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector()
        val ffmpegProcessor: FfmpegProcessor = FfmpegProcessorImp()
        val userNotifier: UserNotifier = JOptionPaneUserNotifier()
        val ffprobeAudioMerger: AudioMerger = FfprobeAudioMerger()
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())

        do {
            val option = userNotifier.divideOrMerge()
            if (option == 0) {
                val selectedFile = fileSelector.selectFile()
                ffmpegProcessor.processVideo(selectedFile)
                userNotifier.showInfo("Processo de corte concluído com sucesso!")
            } else if (option == 1) {
                val selectedFile1 = fileSelector.selectFile()
                val selectedFile2 = fileSelector.selectFile()
                ffprobeAudioMerger.merge(selectedFile1, selectedFile2)
                userNotifier.showInfo("Processo de mesclagem concluído com sucesso!")
            }
        } while (userNotifier.again())

    } catch (e: Exception) {
        JOptionPaneUserNotifier().showError("Programa teve o seguinte desfecho\n$e")
    }
}
