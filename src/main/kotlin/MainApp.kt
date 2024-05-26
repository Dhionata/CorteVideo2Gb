import interfaces.BitrateCalculator
import interfaces.FfmpegProcessor
import interfaces.VideoFileSelector
import ui.JFileChooserVideoFileSelector
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import javax.swing.UIManager

class MainApp(
    private val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector(),
    private val bitrateCalculator: BitrateCalculator = FfmpegBitrateCalculator(),
    private val ffmpegProcessor: FfmpegProcessor = DefaultFfmpegProcessor(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) {
    fun run() {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())

        do {
            val selectedFile = fileSelector.selectFile()
            val bitrate = bitrateCalculator.calculateBitrate(selectedFile)
            if (bitrate > 0) {
                ffmpegProcessor.processVideo(selectedFile)
                userNotifier.showInfo("Processo concluído com sucesso!")
            }
        } while (!userNotifier.again())
    }
}
