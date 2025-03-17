package ui

import audio.adjust.AudioAdjustmentData
import data.Message
import data.streams.audio.SimplifiedAudioStream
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
        val ownerFrame = JFrame().apply {
            defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            setSize(0, 0)
            isUndecorated = true
            isVisible = true
        }

        var selectedOptionIndex = -1
        val dialog = JDialog(ownerFrame, messages.getString("opcoes"), true)

        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            border = EmptyBorder(10, 10, 10, 10)
        }

        if (message?.isNotBlank() == true) {
            val messageLabel = JLabel(message)
            messageLabel.alignmentX = Component.CENTER_ALIGNMENT
            panel.add(messageLabel)
            panel.add(Box.createVerticalStrut(10))
        }

        val buttonsPanel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            alignmentX = Component.CENTER_ALIGNMENT
        }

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

        logger.info("Chosen option: ${if (selectedOptionIndex in options.indices) options[selectedOptionIndex] else "X"}")

        ownerFrame.dispose()

        return selectedOptionIndex
    }

    override fun option(): Int {
        val options = arrayOf(
            messages.getString("dividir"),
            messages.getString("mesclar"),
            messages.getString("unir"),
            messages.getString("legenda"),
            messages.getString("atrasar/adiantar"),
            messages.getString("reencodar"),
            ".any -> .mp4",
            messages.getString("calcular_qualidade"),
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
        ).also { logger.info(messages.getString("sem_espaco")) }
    }

    override fun codecSelection(availableCodecs: Array<String>): String {
        val result = JOptionPane.showInputDialog(
            null, "${messages.getString("selecionar_codec")}", "${messages.getString("selecao_de_codec")}", JOptionPane.QUESTION_MESSAGE, null, availableCodecs, availableCodecs[0]
        ) as? String

        logger.info("codecSelection:\n$result")

        if (result == null) exitProcess(0)

        return result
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
                dialog, panelHolder, panel1, file1, messages.getString("selecione_streams_audio"), nextButtonText = messages.getString("avancar"), nextButtonAction = {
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
                        })
                })
        }

        showFirstPanel()
        dialog.isVisible = true

        return selectedStreams.also { pairs -> logger.info("selectedStreams: ${pairs.joinToString(" ")}") }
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
            null, mainPanel, messages.getString("ajustar_fluxos_de_audio"), JOptionPane.DEFAULT_OPTION, JOptionPane.PLAIN_MESSAGE, null, options, options[0]
        )

        if (result != JOptionPane.OK_OPTION) {
            exitProcess(0)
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
            selectedStreams, adjustmentValue, isAdvance
        ).also {
            logger.info("AudioAdjustmentData:\nSelected Streams: ${it.selectedStreams}\nAdjustment Value: ${it.adjustmentValue}\nIs Advance: ${it.isAdvance}")
        }
    }

    override fun confirmation(message: String): Boolean {
        val result = JOptionPane.showConfirmDialog(null, message, messages.getString("deseja_instalar"), JOptionPane.YES_NO_OPTION)

        if (result == JOptionPane.CLOSED_OPTION) {
            exitProcess(0)
        }

        return (result == JOptionPane.YES_OPTION).also {
            logger.info("result == YES_OPTION == $it")
        }
    }

    override fun expectedSize(): Double? {
        var result: String?
        do {
            result = JOptionPane.showInputDialog(null, messages.getString("tamanho_desejado"))
            // If user clicks cancel or closes the dialog, exit the program.
            if (result == null) exitProcess(0)
            // If the user pressed OK without entering anything, we return null.
            if (result.isBlank()) {
                logger.info("expectedSize == null (empty input)")
                return null
            }
            // Check that the input consists only of digits with an optional decimal point.
            if (!result.matches(Regex("^\\d+(\\.\\d+)?$"))) {
                showWarning(messages.getString("numero_valido"))
                continue
            }
            val size = result.toDoubleOrNull()
            if (size == null || size >= 100) {
                showWarning(messages.getString("tamanho_valido"))
                continue
            }
            logger.info("expectedSize == $size")
            return size
        } while (true)
    }

    override fun whichExtension(original: String): String {
        val result = JOptionPane.showInputDialog(
            null, messages.getString("extensao_desejada_descricao") + "\nOriginal: $original", messages.getString("extensao_desejada"), JOptionPane.QUESTION_MESSAGE
        )

        if (result == null) exitProcess(0)

        return result
    }

    private fun createCheckbox(streamMap: Map<String, String>): JCheckBox {
        val simplifiedAudioStream = SimplifiedAudioStream(streamMap)
        val intBitrate = simplifiedAudioStream.bitrate?.toIntOrNull()
        val formatedBitRate = if (intBitrate != null && intBitrate > 10000) intBitrate.div(1000).toString() else simplifiedAudioStream.bitrate

        val checkboxText = "${
            if (simplifiedAudioStream.language == "Unknown") {
                "${messages.getString("titulo")}: ${simplifiedAudioStream.title}"
            } else {
                "${messages.getString("idioma")}: ${simplifiedAudioStream.language}"
            }
        } |" + " ${messages.getString("codec")}: ${simplifiedAudioStream.codec} |" + " ${messages.getString("taxa_amostragem")}: ${simplifiedAudioStream.sampleRate} Hz |" + " ${
            messages.getString(
                "canais"
            )
        }: ${simplifiedAudioStream.channels} |" + " ${messages.getString("taxa_bits")}: $formatedBitRate kb/s"

        return JCheckBox("Stream ${simplifiedAudioStream.index} - $checkboxText").also { logger.info("createCheckbox\n${it.text}") }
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

    override fun selectComparisonMethod(availableMethods: Array<String>): String {
        val result = JOptionPane.showInputDialog(
            null, messages.getString("selecione_metodo_comparacao"), messages.getString("selecao_metodo"), JOptionPane.QUESTION_MESSAGE, null, availableMethods, availableMethods[0]
        ) as? String

        if (result == null) exitProcess(0)

        return result
    }

    override fun selectVideoStream(file1: File, file2: File): File {
        showOptionDialog(messages.getString("selecione_fluxo_video"), arrayOf(file1.name, file2.name)).let { option ->
            return when (option) {
                0 -> file1
                1 -> file2
                else -> {
                    exitProcess(0)
                }
            }
        }
    }
}
