package ui

import data.AudioAdjustmentData
import data.Message
import ui.interfaces.UserNotifier
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.text.MessageFormat
import java.util.logging.Logger
import javax.swing.Box
import javax.swing.BoxLayout
import javax.swing.ButtonGroup
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JDialog
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JRadioButton
import javax.swing.JTextField
import javax.swing.UIManager
import javax.swing.border.EmptyBorder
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

    private fun showOptionDialog(message: String? = "", options: Array<String>): Int {
        var selectedOptionIndex = -1
        val dialog = JDialog(null as JFrame?, messages.getString("opcoes"), true)

        val panel = JPanel()
        panel.layout = BoxLayout(panel, BoxLayout.Y_AXIS)
        panel.border = EmptyBorder(10, 10, 10, 10)

        if (message?.isNotBlank() == true) {
            val messageLabel = JLabel(message)
            messageLabel.alignmentX = Component.CENTER_ALIGNMENT
            panel.add(messageLabel)
            panel.add(Box.createVerticalStrut(10))
        }

        val buttonsPanel = JPanel()
        buttonsPanel.layout = BoxLayout(buttonsPanel, BoxLayout.Y_AXIS)
        buttonsPanel.alignmentX = Component.CENTER_ALIGNMENT

        val buttons = options.mapIndexed { index, optionText ->
            val button = JButton(optionText)
            button.alignmentX = Component.CENTER_ALIGNMENT
            button.addActionListener {
                selectedOptionIndex = index
                dialog.dispose()
            }
            button
        }

        val maxWidth = buttons.maxOfOrNull { it.preferredSize.width } ?: 0
        val maxHeight = buttons.maxOfOrNull { it.preferredSize.height } ?: 0

        buttons.forEach { button ->
            button.preferredSize = Dimension(maxWidth, maxHeight)
            button.maximumSize = Dimension(maxWidth, maxHeight)
        }

        buttons.forEach { button ->
            buttonsPanel.add(button)
            buttonsPanel.add(Box.createVerticalStrut(5))
        }

        panel.add(buttonsPanel)
        panel.add(Box.createVerticalGlue())

        dialog.contentPane = panel
        dialog.pack()
        dialog.setLocationRelativeTo(null)

        dialog.defaultCloseOperation = JDialog.DO_NOTHING_ON_CLOSE
        dialog.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(e: WindowEvent?) {
                exitProcess(0)
            }
        })

        dialog.isVisible = true

        logger.info(
            "Chosen option: ${
                if (selectedOptionIndex in options.indices) options[selectedOptionIndex] else "X"
            }"
        )

        return selectedOptionIndex
    }

    override fun option(): Int {
        val options = arrayOf(
            messages.getString("dividir"),
            messages.getString("mesclar"),
            messages.getString("unir"),
            messages.getString("legenda"),
            messages.getString("atrasar/adiantar")
        )
        return showOptionDialog(options = options)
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

    override fun codecSelection(availableCodecs: Array<String>): String {
        return JOptionPane.showInputDialog(
            null,
            "${messages.getString("selecionar_codec")}",
            "${messages.getString("selecao_de_codec")}",
            JOptionPane.QUESTION_MESSAGE,
            null,
            availableCodecs,
            availableCodecs[0]
        ) as? String ?: "libx265"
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
            showPanel(dialog,
                panelHolder,
                panel1,
                file1,
                messages.getString("selecione_streams_audio"),
                nextButtonText = messages.getString("avancar"),
                nextButtonAction = {
                    showPanel(dialog,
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
                        })
                })
        }

        showFirstPanel()
        dialog.isVisible = true

        return selectedStreams
    }

    override fun adjustAudioStreams(
        audioStreams: List<Map<String, String>>,
    ): AudioAdjustmentData? {
        val selectedStreams = mutableListOf<Map<String, String>>()

        if (audioStreams.isEmpty()) {
            showError(messages.getString("no_audio_streams_found"))
            return null
        }

        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            alignmentX = Component.LEFT_ALIGNMENT
        }

        val checkboxes = audioStreams.map { stream ->
            val checkbox = createCheckbox(stream)
            checkbox.alignmentX = Component.LEFT_ALIGNMENT
            panel.add(checkbox)
            checkbox
        }

        panel.maximumSize = panel.preferredSize

        val adjustmentField = JTextField(10)
        adjustmentField.maximumSize = adjustmentField.preferredSize

        val adjustmentPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.X_AXIS)
            alignmentX = Component.LEFT_ALIGNMENT
            add(JLabel(messages.getString("insira_o_valor")))
            add(Box.createHorizontalStrut(5))
            add(adjustmentField)
        }

        val advanceRadio = JRadioButton(messages.getString("adiantar"))
        val delayRadio = JRadioButton(messages.getString("atrasar")).apply {
            isSelected = true
        }

        ButtonGroup().apply {
            add(advanceRadio)
            add(delayRadio)
        }

        val radioPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.X_AXIS)
            alignmentX = Component.LEFT_ALIGNMENT
            add(advanceRadio)
            add(Box.createHorizontalStrut(10))
            add(delayRadio)
            maximumSize = preferredSize
        }

        val mainPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(panel)
            add(Box.createVerticalStrut(10))
            add(adjustmentPanel)
            add(Box.createVerticalStrut(10))
            add(radioPanel)

            alignmentX = Component.LEFT_ALIGNMENT
            maximumSize = preferredSize
        }

        val options = arrayOf(messages.getString("confirmar"), messages.getString("cancelar"))

        val result = JOptionPane.showOptionDialog(
            null,
            mainPanel,
            messages.getString("ajustar_fluxos_de_audio"),
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            options,
            options[0]
        )

        if (result != JOptionPane.OK_OPTION) {
            return null
        }

        checkboxes.forEachIndexed { index, checkbox ->
            if (checkbox.isSelected) {
                selectedStreams.add(audioStreams[index])
            }
        }

        val adjustmentValue = adjustmentField.text.toDoubleOrNull()

        if (adjustmentValue == null || adjustmentValue <= 0) {
            showError(messages.getString("valor_valido"))
            return adjustAudioStreams(audioStreams)
        }

        val isAdvance = advanceRadio.isSelected

        return AudioAdjustmentData(
            selectedStreams,
            adjustmentValue,
            isAdvance
        )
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
        finishButtonAction: (() -> Unit)? = null,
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

}
