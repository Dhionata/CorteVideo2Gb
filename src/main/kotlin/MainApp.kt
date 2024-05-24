import interfaces.BitrateCalculator
import interfaces.FfmpegProcessor
import interfaces.SegmentTimeCalculator
import interfaces.VideoFileSelector
import javax.swing.JOptionPane
import javax.swing.UIManager

// Main application class
class MainApp(
    private val fileSelector: VideoFileSelector = JFileChooserVideoFileSelector(),
    private val bitrateCalculator: BitrateCalculator = FfmpegBitrateCalculator(),
    private val segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator(),
    private val ffmpegProcessor: FfmpegProcessor = DefaultFfmpegProcessor(),
) {
    fun run() {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())

        val selectedFile = fileSelector.selectFile()
        if (selectedFile != null) {
            val bitrate = bitrateCalculator.calculateBitrate(selectedFile)
            if (bitrate > 0) {
                val segmentTimeSeconds = segmentTimeCalculator.calculateSegmentTime(bitrate)
                ffmpegProcessor.processVideo(selectedFile, segmentTimeSeconds)
            } else {
                JOptionPane.showMessageDialog(
                    null,
                    "Não foi possível obter o bitrate do arquivo.",
                    "Erro",
                    JOptionPane.ERROR_MESSAGE
                )
            }
        } else {
            JOptionPane.showMessageDialog(
                null,
                "Nenhum arquivo foi selecionado.",
                "Atenção",
                JOptionPane.WARNING_MESSAGE
            )
        }
    }
}
