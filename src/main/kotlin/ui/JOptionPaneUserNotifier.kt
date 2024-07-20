package ui

import ui.interfaces.UserNotifier
import java.io.File
import java.util.logging.Logger
import javax.swing.BoxLayout
import javax.swing.JCheckBox
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JProgressBar
import javax.swing.UIManager
import kotlin.system.exitProcess

class JOptionPaneUserNotifier : UserNotifier {
    private val logger = Logger.getLogger(this.javaClass.name)

    init {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    }

    override fun showError(message: String) {
        JOptionPane.showMessageDialog(null, message, "Erro", JOptionPane.ERROR_MESSAGE)
        logger.severe(message)
    }

    override fun showWarning(message: String) {
        JOptionPane.showMessageDialog(null, message, "Atenção", JOptionPane.WARNING_MESSAGE)
        logger.warning(message)
    }

    override fun showInfo(message: String) {
        JOptionPane.showMessageDialog(null, message, "Informação", JOptionPane.INFORMATION_MESSAGE)
        logger.info(message)
    }

    override fun again(): Boolean {
        val option = JOptionPane.showConfirmDialog(
            null,
            "Deseja cortar/mescar mais algum vídeo?",
            "Executar novamente",
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE,
        )
        logger.info("Opção: ${if (option == 0) "true" else if (option == 1) "false" else "X"}")

        return option == 0
    }

    private fun showOptionDialog(message: String, options: Array<String>): Int {
        val option = JOptionPane.showOptionDialog(
            null,
            message,
            "Escolha",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options,
            options[0]
        )
        if (option == -1) exitProcess(0)

        logger.info(
            "Opção escolhida: ${
                when (option) {
                    0 -> options[0]
                    1 -> options[1]
                    else -> "X"
                }
            }"
        )

        return option
    }

    override fun divideOrMerge(): Int {
        val options = arrayOf("Dividir", "Mesclar")
        return showOptionDialog("Deseja dividir ou mesclar?", options)
    }

    override fun smallFile(): Int {
        val options = arrayOf("Outro Arquivo", "Encerrar")
        return showOptionDialog(
            "Arquivo selecionado tem menos de 2Gb\nDeseja selecionar outro arquivo ou encerrar o programa?", options
        )
    }

    override fun noFreeSpace() {
        JOptionPane.showMessageDialog(
            null,
            "O tamanho do(s) arquivo(s) selecionado(s) é maior\ndo que o espaço aproximadamente necessário " +
                    "no\narmazenamento interno.",
            "Sem espaço",
            JOptionPane.WARNING_MESSAGE
        )
    }

    override fun selectAudioStreams(
        audioStreams1: List<Map<String, String>>,
        audioStreams2: List<Map<String, String>>,
        file1: File,
        file2: File,
    ): List<Pair<File, Map<String, String>>> {
        val panel1 = JPanel()
        val panel2 = JPanel()
        panel1.layout = BoxLayout(panel1, BoxLayout.Y_AXIS)
        panel2.layout = BoxLayout(panel2, BoxLayout.Y_AXIS)

        val checkboxes1 = audioStreams1.map { stream ->
            val checkbox = createCheckbox(stream)
            panel1.add(checkbox)
            checkbox
        }

        val checkboxes2 = audioStreams2.map { stream ->
            val checkbox = createCheckbox(stream)
            panel2.add(checkbox)
            checkbox
        }

        JOptionPane.showMessageDialog(
            null, panel1, "Selecione as streams de áudio do primeiro arquivo: ${file1.name}", JOptionPane.PLAIN_MESSAGE
        )

        JOptionPane.showMessageDialog(
            null, panel2, "Selecione as streams de áudio do segundo arquivo: ${file2.name}", JOptionPane.PLAIN_MESSAGE
        )

        val selectedStreams = mutableListOf<Pair<File, Map<String, String>>>()
        logger.info("selectedStreams: $selectedStreams")

        checkboxes1.forEachIndexed { index, checkbox ->
            if (checkbox.isSelected) {
                selectedStreams.add(file1 to audioStreams1[index])
            }
        }

        checkboxes2.forEachIndexed { index, checkbox ->
            if (checkbox.isSelected) {
                selectedStreams.add(file2 to audioStreams2[index])
            }
        }

        return selectedStreams
    }

    private fun createCheckbox(stream: Map<String, String>): JCheckBox {
        val language = stream["language"] ?: "Unknown"
        val codec = stream["codec_name"] ?: "Unknown"
        val sampleRate = stream["sample_rate"] ?: "Unknown"
        val channels = stream["channels"] ?: "Unknown"
        val bitrate = stream["bit_rate"] ?: "Unknown"

        val checkboxText =
            "Idioma: $language | Codec: $codec | Taxa de amostragem: $sampleRate Hz | Canais: $channels | Taxa de bits:$bitrate"
        return JCheckBox("Stream ${stream["index"]} - $checkboxText").also { logger.info("createCheckbox\n$it") }
    }

    inner class ProgressFrame {
        val frame: JFrame
        private val progressBar: JProgressBar = JProgressBar(0, 100)
        private val statusLabel = JLabel("Tempo restante")

        init {
            logger.info("ProgressFrame called")

            progressBar.value = 0
            progressBar.isStringPainted = true

            val panel = JPanel()

            panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS) // Layout vertical

            panel.add(statusLabel)
            panel.add(progressBar)

            frame = JFrame("Progresso do Comando")
            frame.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            frame.isResizable = false
            frame.contentPane.add(panel)
            frame.setLocationRelativeTo(null)
            frame.pack()
        }

        fun updateProgress(progress: Int) {
            progressBar.value = progress
        }

        fun updateStatusLabel(status: String) {
            statusLabel.text = status
        }

        fun close() {
            frame.dispose()
        }
    }
}
