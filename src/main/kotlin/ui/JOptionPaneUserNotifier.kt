package ui

import data.Message
import ui.interfaces.UserNotifier
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.text.MessageFormat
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
    private val messages = Message().messages

    init {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    }

    override fun showError(message: String) {
        JOptionPane.showMessageDialog(null, message, messages.getString("erro"), JOptionPane.ERROR_MESSAGE)
        logger.severe(message)
    }

    override fun showWarning(message: String) {
        JOptionPane.showMessageDialog(null, message, messages.getString("atencao"), JOptionPane.WARNING_MESSAGE)
        logger.warning(message)
    }

    override fun showInfo(message: String) {
        JOptionPane.showMessageDialog(null, message, messages.getString("informacao"), JOptionPane.INFORMATION_MESSAGE)
        logger.info(message)
    }

    override fun again(): Boolean {
        val option = JOptionPane.showConfirmDialog(
            null,
            messages.getString("executar_novamente"),
            messages.getString("executar_novamente"),
            JOptionPane.YES_NO_OPTION,
            JOptionPane.QUESTION_MESSAGE,
        )
        logger.info("Option: ${if (option == 0) "true" else if (option == 1) "false" else "X"}")

        return option == 0
    }

    private fun showOptionDialog(message: String, options: Array<String>): Int {
        val option = JOptionPane.showOptionDialog(
            null,
            message,
            messages.getString("opcoes"),
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.QUESTION_MESSAGE,
            null,
            options,
            options[0]
        )
        if (option == JOptionPane.CLOSED_OPTION) exitProcess(0)

        logger.info(
            "Chosen option: ${
                when (option) {
                    0 -> options[0]
                    1 -> options[1]
                    2 -> options[2]
                    else -> "X"
                }
            }"
        )

        return option
    }

    override fun divideOrMerge(): Int {
        val options = arrayOf(messages.getString("dividir"), messages.getString("mesclar"), messages.getString("unir"))
        return showOptionDialog(messages.getString("dividir_ou_mesclar"), options)
    }

    override fun smallFile(): Int {
        val options = arrayOf(messages.getString("outro_arquivo"), messages.getString("encerrar"))
        return showOptionDialog(messages.getString("arquivo_pequeno"), options)
    }

    override fun noFreeSpace() {
        JOptionPane.showMessageDialog(
            null,
            messages.getString("sem_espaco"),
            messages.getString("sem_espaco"),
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

        val option1 = JOptionPane.showConfirmDialog(
            null,
            panel1,
            MessageFormat.format(messages.getString("selecione_streams_audio1"), file1.name),
            JOptionPane.PLAIN_MESSAGE
        )

        if (option1 == JOptionPane.CLOSED_OPTION) exitProcess(0)

        val option2 = JOptionPane.showConfirmDialog(
            null,
            panel2,
            MessageFormat.format(messages.getString("selecione_streams_audio2"), file2.name),
            JOptionPane.PLAIN_MESSAGE
        )

        if (option2 == JOptionPane.CLOSED_OPTION) exitProcess(0)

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
        val language = stream["language"] ?: stream["tags.language"] ?: "Unknown"
        val codec = stream["codec_name"] ?: "Unknown"
        val sampleRate = stream["sample_rate"] ?: "Unknown"
        val channels = stream["channels"] ?: "Unknown"
        val bitrate = stream["bit_rate"] ?: stream["tags.BPS"] ?: stream["tags.BPS-eng"] ?: "Unknown"

        val checkboxText =
            "${messages.getString("idioma")}: $language | " +
                    "${messages.getString("codec")}: $codec | " +
                    "${messages.getString("taxa_amostragem")}: $sampleRate Hz | " +
                    "${messages.getString("canais")}: $channels | " +
                    "${messages.getString("taxa_bits")}: $bitrate"
        return JCheckBox("Stream ${stream["index"]} - $checkboxText").also { logger.info("createCheckbox\n$it") }
    }

    inner class ProgressFrame(private val process: Process?) {
        val frame: JFrame
        private val progressBar: JProgressBar = JProgressBar(0, 100)
        private val statusLabel = JLabel(messages.getString("tempo_restante"))
        var userCancelled = false

        init {
            logger.info("ProgressFrame called")

            progressBar.value = 0
            progressBar.isStringPainted = true

            val panel = JPanel()
            panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)
            panel.add(statusLabel)
            panel.add(progressBar)

            frame = JFrame(messages.getString("progresso_do_comando"))
            frame.defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            frame.isResizable = false
            frame.contentPane.add(panel)
            frame.setLocationRelativeTo(null)
            frame.pack()

            frame.addWindowListener(object : WindowAdapter() {
                override fun windowClosing(e: WindowEvent?) {
                    process?.destroy()
                    userCancelled = true
                    logger.info("Process destroyed because window was closed.\n$e")
                }
            })
        }

        fun updateProgress(progress: Int) {
            if (frame.extendedState != JFrame.ICONIFIED) {
                frame.isVisible = true
                progressBar.value = progress
            }
        }

        fun updateStatusLabel(status: String) {
            if (frame.extendedState != JFrame.ICONIFIED) {
                frame.isVisible = true
                statusLabel.text = status
            }
        }

        fun close() {
            frame.dispose()
        }
    }
}
