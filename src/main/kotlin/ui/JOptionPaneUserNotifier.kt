package ui

import data.Message
import ui.interfaces.UserNotifier
import java.awt.BorderLayout
import java.awt.FlowLayout
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.text.MessageFormat
import java.util.logging.Logger
import javax.swing.BoxLayout
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JDialog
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
                    3 -> options[3]
                    else -> "X"
                }
            }"
        )

        return option
    }

    override fun option(): Int {
        val options = arrayOf(
            messages.getString("dividir"), messages.getString("mesclar"), messages.getString
                ("unir"), messages.getString("legenda")
        )
        return showOptionDialog(messages.getString("dividir_ou_mesclar"), options)
    }

    override fun smallFile(): Int {
        val options = arrayOf(messages.getString("outro_arquivo"), messages.getString("encerrar"))
        return showOptionDialog(messages.getString("arquivo_pequeno"), options)
    }

    override fun noFreeSpace() {
        JOptionPane.showMessageDialog(
            null, messages.getString("sem_espaco"), messages.getString("sem_espaco"), JOptionPane.WARNING_MESSAGE
        )
    }

    override fun selectAudioStreams(
        audioStreams1: List<Map<String, String>>,
        audioStreams2: List<Map<String, String>>,
        file1: File,
        file2: File,
    ): List<Pair<File, Map<String, String>>> {
        val selectedStreams = mutableListOf<Pair<File, Map<String, String>>>()

        val panel1 = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
        }
        val panel2 = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
        }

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

        val panelHolder = JPanel(BorderLayout())
        val dialog = JDialog(null as JFrame?, true).apply {
            layout = BorderLayout()
            isResizable = false
            setLocationRelativeTo(null)
            pack()

            addWindowListener(object : WindowAdapter() {
                override fun windowClosing(e: WindowEvent) {
                    exitProcess(0)
                }
            })
        }

        dialog.add(panelHolder, BorderLayout.CENTER)

        fun showFirstPanel() {
            showPanel(
                dialog,
                panelHolder,
                panel1,
                file1,
                messages.getString("selecione_streams_audio"),
                nextButtonText = messages.getString("avancar"),
                nextButtonAction = {
                    showPanel(
                        dialog,
                        panelHolder,
                        panel2,
                        file2,
                        messages.getString("selecione_streams_audio"),
                        backButtonText = messages.getString("voltar"),
                        backButtonAction = { showFirstPanel() },
                        finishButtonText = messages.getString("concluir"),
                        finishButtonAction = {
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
                            dialog.dispose()
                        }
                    )
                }
            )
        }

        showFirstPanel()
        dialog.isVisible = true

        return selectedStreams
    }

    override fun codecSelection(availableCodecs: Array<String>): String {
        return JOptionPane.showInputDialog(
            null,
            "Select a codec to use:",
            "Codec Selection",
            JOptionPane.QUESTION_MESSAGE,
            null,
            availableCodecs,
            availableCodecs[0]
        ) as? String ?: "libx265"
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

    private fun showPanel(
        dialog: JDialog,
        panelHolder: JPanel,
        panel: JPanel,
        file: File,
        title: String,
        nextButtonText: String? = null,
        nextButtonAction: (() -> Unit)? = null,
        backButtonText: String? = null,
        backButtonAction: (() -> Unit)? = null,
        finishButtonText: String? = null,
        finishButtonAction: (() -> Unit)? = null
    ) {
        dialog.title = MessageFormat.format(title, file.name)
        panelHolder.removeAll()
        panelHolder.add(panel, BorderLayout.CENTER)

        val buttonPanel = JPanel(FlowLayout(FlowLayout.RIGHT)).apply {
            backButtonText?.let {
                add(JButton(it).apply { addActionListener { backButtonAction?.invoke() } })
            }
            nextButtonText?.let {
                add(JButton(it).apply { addActionListener { nextButtonAction?.invoke() } })
            }
            finishButtonText?.let {
                add(JButton(it).apply { addActionListener { finishButtonAction?.invoke() } })
            }
        }

        panelHolder.add(buttonPanel, BorderLayout.SOUTH)
        panelHolder.revalidate()
        panelHolder.repaint()

        val maxPanelWidth = panel.preferredSize.width
        val maxButtonWidth = buttonPanel.preferredSize.width
        val maxWidth = maxOf(maxPanelWidth, maxButtonWidth)

        dialog.setSize(maxWidth + 20, dialog.preferredSize.height)
        dialog.pack()
        dialog.setLocationRelativeTo(null)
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
