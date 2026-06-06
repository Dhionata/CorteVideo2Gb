package ui.userNotifier

import audio.adjust.AudioAdjustmentData
import data.Message
import data.streams.audio.AudioStream
import java.awt.BorderLayout
import java.awt.Component
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.text.MessageFormat
import java.util.*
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
import javax.swing.ToolTipManager
import javax.swing.border.EmptyBorder
import org.slf4j.LoggerFactory
import ui.OperationCancelledException

/**
 * Implementation of [UserNotifier] that uses Swing's [JOptionPane] and custom [JDialog]s.
 *
 * It provides various modal dialogs for error messages, warnings, confirmations, and
 * complex input forms (like selecting audio streams or adjusting sync).
 *
 * @property messages Resource bundle for localized text.
 */
class JOptionPaneUserNotifier(private val messages: ResourceBundle = Message().messages) :
    UserNotifier {

    companion object {
        private val logger = LoggerFactory.getLogger(JOptionPaneUserNotifier::class.java)
    }

    override fun showError(message: String) {
        logger.error("Showing error dialog: {}", message)
        JOptionPane.showMessageDialog(
            null,
            message,
            messages.getString("erro"),
            JOptionPane.ERROR_MESSAGE
        )
    }

    override fun showWarning(message: String) {
        logger.warn("Showing warning dialog: {}", message)
        JOptionPane.showMessageDialog(
            null,
            message,
            messages.getString("atencao"),
            JOptionPane.WARNING_MESSAGE
        )
    }

    override fun showInfo(message: String) {
        logger.info("Showing info dialog: {}", message)
        JOptionPane.showMessageDialog(
            null,
            message,
            messages.getString("informacao"),
            JOptionPane.INFORMATION_MESSAGE
        )
    }

    override fun again(): Boolean {
        logger.info("Asking user 'Do you want to do another operation?'")
        val option =
            JOptionPane.showConfirmDialog(
                null,
                messages.getString("executar_novamente"),
                messages.getString("executar_novamente"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.PLAIN_MESSAGE,
            )
        val result = option == JOptionPane.YES_OPTION
        logger.info("User chose to run again: $result (raw option: $option)")
        return result
    }

    private fun showOptionDialog(
        message: String? = "",
        options: Array<String>,
        tooltips: Array<String>? = null,
    ): Int {
        logger.info(
            "Showing option dialog with message: '$message' and options: ${options.joinToString()}"
        )
        ToolTipManager.sharedInstance().initialDelay = 500
        val ownerFrame =
            JFrame().apply {
                defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
                setSize(0, 0)
                isUndecorated = true
                isVisible = true
            }

        var selectedOptionIndex = -1
        val dialog = JDialog(ownerFrame, messages.getString("opcoes"), true)

        val panel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                border = EmptyBorder(10, 10, 10, 10)
            }

        if (message?.isNotBlank() == true) {
            val messageLabel = JLabel(message)
            messageLabel.alignmentX = Component.CENTER_ALIGNMENT
            panel.add(messageLabel)
            panel.add(Box.createVerticalStrut(10))
        }

        val buttonsPanel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                alignmentX = Component.CENTER_ALIGNMENT
            }

        val buttons =
            options.mapIndexed { index, optionText ->
                JButton(optionText).apply {
                    alignmentX = Component.CENTER_ALIGNMENT
                    if (tooltips != null && index < tooltips.size) {
                        toolTipText = tooltips[index]
                    }
                    if (optionText == messages.getString("dovi_to_hdr10plus") ||
                        optionText == messages.getString("dovi_to_hdr10plus_dynamic") ||
                        optionText == messages.getString("remove_dovi_keep_hdr10plus")
                    ) {
                        isEnabled = false
                        toolTipText = "Desativado (futura implementação)"
                    } else {
                        addActionListener {
                            selectedOptionIndex = index
                            dialog.dispose()
                        }
                    }
                }
            }

        val maxWidth = buttons.maxOfOrNull { it.preferredSize.width } ?: 0
        val maxHeight = buttons.maxOfOrNull { it.preferredSize.height } ?: 0

        buttons.forEach { button ->
            button.preferredSize = Dimension(maxWidth, maxHeight)
            button.maximumSize = Dimension(maxWidth, maxHeight)
            buttonsPanel.add(button)
            buttonsPanel.add(Box.createVerticalStrut(5))
        }

        panel.add(buttonsPanel)
        panel.add(Box.createVerticalGlue())

        dialog.contentPane = panel
        dialog.pack()
        dialog.setLocationRelativeTo(null)
        dialog.defaultCloseOperation = JDialog.DO_NOTHING_ON_CLOSE

        dialog.addWindowListener(
            object : WindowAdapter() {
                override fun windowClosing(e: WindowEvent?) {
                    logger.info("User closed the option dialog window.")
                    selectedOptionIndex = -1
                    dialog.dispose()
                }
            }
        )

        dialog.isVisible = true
        ownerFrame.dispose()

        requireOptionIndex(selectedOptionIndex, options.size, "Option dialog cancelled.")

        val chosenOptionText =
            if (selectedOptionIndex in options.indices) options[selectedOptionIndex]
            else "N/A (Closed)"
        logger.info("User chose option index: $selectedOptionIndex ('$chosenOptionText')")
        return selectedOptionIndex
    }

    override fun option(): Int {
        val options =
            arrayOf(
                messages.getString("dividir"),
                messages.getString("mesclar"),
                messages.getString("unir"),
                messages.getString("legenda"),
                messages.getString("atrasar/adiantar"),
                messages.getString("reencodar"),
                ".any -> .mp4",
                messages.getString("calcular_qualidade"),
                messages.getString("converter_para_mp4"),
                messages.getString("dovi_to_hdr10plus"),
                messages.getString("dovi_to_hdr10plus_dynamic"),
                messages.getString("remove_dovi_keep_hdr10plus"),
            )

        val tooltips =
            arrayOf(
                messages.getString("dividir_hint"),
                messages.getString("mesclar_hint"),
                messages.getString("unir_hint"),
                messages.getString("legenda_hint"),
                messages.getString("atrasar_adiantar_hint"),
                messages.getString("reencodar_hint"),
                messages.getString("extension_hint"),
                messages.getString("calcular_qualidade_hint"),
                messages.getString("converter_para_mp4_hint"),
                messages.getString("dovi_to_hdr10plus_hint"),
                messages.getString("dovi_to_hdr10plus_dynamic_hint"),
                messages.getString("remove_dovi_keep_hdr10plus_hint"),
            )

        return showOptionDialog(options = options, tooltips = tooltips)
    }

    override fun smallFile(): Int {
        val options = arrayOf(messages.getString("outro_arquivo"), messages.getString("encerrar"))
        return showOptionDialog(messages.getString("arquivo_pequeno"), options)
    }

    override fun noFreeSpace() {
        val message = messages.getString("sem_espaco")
        logger.warn("Showing 'no free space' warning: $message")
        JOptionPane.showMessageDialog(null, message, message, JOptionPane.WARNING_MESSAGE)
    }

    override fun codecSelection(availableCodecs: Array<String>): String {
        logger.info("Asking user to select a codec from ${availableCodecs.size} options.")
        val result =
            JOptionPane.showInputDialog(
                null,
                "${messages.getString("selecionar_codec")}",
                "${messages.getString("selecao_de_codec")}",
                JOptionPane.PLAIN_MESSAGE,
                null,
                availableCodecs,
                availableCodecs.getOrNull(0)
            ) as?
                    String

        if (result == null) {
            logger.info("User cancelled codec selection.")
        }

        val codec = requireSelection(result, "Codec selection cancelled.")
        logger.info("User selected codec: '$codec'")
        return codec
    }

    override fun selectAudioStreams(
        audioStreams1: List<AudioStream>,
        audioStreams2: List<AudioStream>,
        file1: File,
        file2: File,
    ): List<Pair<File, AudioStream>> {
        logger.info(
            "Starting audio stream selection for file1='${file1.name}' (${audioStreams1.size} streams) and file2='${file2.name}' (${audioStreams2.size} streams)."
        )
        val selectedStreams = mutableListOf<Pair<File, AudioStream>>()

        val panel1 = JPanel().apply { layout = BoxLayout(this, BoxLayout.Y_AXIS) }
        val panel2 = JPanel().apply { layout = BoxLayout(this, BoxLayout.Y_AXIS) }

        val checkboxes1 =
            audioStreams1.map { stream -> createCheckbox(stream).also { panel1.add(it) } }
        val checkboxes2 =
            audioStreams2.map { stream -> createCheckbox(stream).also { panel2.add(it) } }

        val panelHolder = JPanel(BorderLayout())
        var cancelled = false
        val dialog =
            JDialog(null as JFrame?, true).apply {
                layout = BorderLayout()
                isResizable = false
                setLocationRelativeTo(null)
                addWindowListener(
                    object : WindowAdapter() {
                        override fun windowClosing(e: WindowEvent) {
                            logger.info("User closed the audio stream selection dialog.")
                            cancelled = true
                            dispose()
                        }
                    }
                )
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
                                if (checkbox.isSelected)
                                    selectedStreams.add(file1 to audioStreams1[index])
                            }
                            checkboxes2.forEachIndexed { index, checkbox ->
                                if (checkbox.isSelected)
                                    selectedStreams.add(file2 to audioStreams2[index])
                            }
                            dialog.dispose()
                        }
                    )
                }
            )
        }

        showFirstPanel()
        dialog.isVisible = true

        if (cancelled) {
            throw OperationCancelledException("Audio stream selection cancelled.")
        }

        logger.info("Final selected audio streams: ${selectedStreams.size} stream(s).")
        selectedStreams.forEach { (file, stream) ->
            logger.debug("Selected: ${file.name} - Stream Index: ${stream.index}")
        }
        return selectedStreams
    }

    override fun adjustAudioStreams(
        audioStreams: List<AudioStream>,
    ): AudioAdjustmentData {
        logger.info("Starting audio adjustment dialog for ${audioStreams.size} streams.")
        if (audioStreams.isEmpty()) {
            val errorMessage = messages.getString("no_audio_streams_found")
            showError(errorMessage)
            logger.error("adjustAudioStreams called with no audio streams.")
            throw IllegalArgumentException(errorMessage)
        }

        val panel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                alignmentX = Component.LEFT_ALIGNMENT
            }
        val checkboxes =
            audioStreams.map { stream ->
                createCheckbox(stream).apply {
                    alignmentX = Component.LEFT_ALIGNMENT
                    panel.add(this)
                }
            }
        panel.maximumSize = panel.preferredSize

        val adjustmentField = JTextField(10).apply { maximumSize = preferredSize }
        val adjustmentPanel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.X_AXIS)
                alignmentX = Component.LEFT_ALIGNMENT
                add(JLabel(messages.getString("insira_o_valor")))
                add(Box.createHorizontalStrut(5))
                add(adjustmentField)
            }

        val advanceRadio = JRadioButton(messages.getString("adiantar"))
        val delayRadio = JRadioButton(messages.getString("atrasar")).apply { isSelected = true }
        ButtonGroup().apply {
            add(advanceRadio)
            add(delayRadio)
        }
        val radioPanel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.X_AXIS)
                alignmentX = Component.LEFT_ALIGNMENT
                add(advanceRadio)
                add(Box.createHorizontalStrut(10))
                add(delayRadio)
                maximumSize = preferredSize
            }

        val mainPanel =
            JPanel().apply {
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
        val result =
            JOptionPane.showOptionDialog(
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
            logger.info("User cancelled audio adjustment.")
            throw OperationCancelledException("Audio adjustment cancelled.")
        }

        val selectedStreams =
            checkboxes.mapIndexedNotNull { index, checkbox ->
                if (checkbox.isSelected) audioStreams[index] else null
            }
        val adjustmentValue = adjustmentField.text.toDoubleOrNull()

        if (adjustmentValue == null || adjustmentValue <= 0) {
            logger.warn(
                "User entered invalid adjustment value: '${adjustmentField.text}'. Retrying."
            )
            showError(messages.getString("valor_valido"))
            return adjustAudioStreams(audioStreams)
        }

        val isAdvance = advanceRadio.isSelected
        val data = AudioAdjustmentData(selectedStreams, adjustmentValue, isAdvance)
        logger.info("User confirmed audio adjustment with data: $data")
        return data
    }

    override fun confirmation(message: String): Boolean {
        logger.info("Asking user for confirmation: '$message'")
        val result =
            JOptionPane.showConfirmDialog(
                null,
                message,
                messages.getString("deseja_instalar"),
                JOptionPane.YES_NO_OPTION,
                JOptionPane.PLAIN_MESSAGE
            )

        if (result == JOptionPane.CLOSED_OPTION) {
            logger.info("User closed confirmation dialog.")
            throw OperationCancelledException("Confirmation dialog cancelled.")
        }

        val confirmed = (result == JOptionPane.YES_OPTION)
        logger.info("User confirmation response: $confirmed (raw option: $result)")
        return confirmed
    }

    override fun expectedSize(): Double? {
        var result: String?
        do {
            logger.info("Asking user for desired size in GB.")
            result =
                JOptionPane.showInputDialog(
                    null,
                    messages.getString("tamanho_desejado"),
                    "Input",
                    JOptionPane.PLAIN_MESSAGE
                )

            if (result == null) {
                logger.info("User cancelled expected size input.")
                throw OperationCancelledException("Expected size input cancelled.")
            }

            if (result.isBlank()) {
                logger.info(
                    "User provided blank input for size, returning null (default quality mode)."
                )
                return null
            }

            val size = result.toDoubleOrNull()
            if (size == null || size <= 0) {
                logger.warn("User entered invalid size: '$result'. Prompting again.")
                showWarning(messages.getString("numero_valido"))
                continue
            }

            logger.info("User entered expected size: $size GB")
            return size
        } while (true)
    }

    override fun whichExtension(original: String): String {
        logger.info("Asking user for desired extension, original was '$original'.")
        val result =
            JOptionPane.showInputDialog(
                null,
                """${messages.getString("extensao_desejada_descricao")}
Original: $original""",
                messages.getString("extensao_desejada"),
                JOptionPane.PLAIN_MESSAGE
            )

        if (result == null) {
            logger.info("User cancelled desired extension input.")
            throw OperationCancelledException("Desired extension input cancelled.")
        }

        logger.info("User entered desired extension: '$result'")
        return result
    }

    private fun createCheckbox(audioStream: AudioStream): JCheckBox {
        val intBitrate = audioStream.bitrate?.toIntOrNull()
        val formattedBitRate =
            if (intBitrate != null && intBitrate > 1000) (intBitrate / 1000).toString()
            else audioStream.bitrate ?: "N/A"

        val langOrTitle =
            if (audioStream.language != null && audioStream.language != "Unknown") {
                "${messages.getString("idioma")}: ${audioStream.language}"
            } else {
                "${messages.getString("titulo")}: ${audioStream.title ?: "N/A"}"
            }

        val checkboxText =
            "Stream ${audioStream.index} - $langOrTitle | ${messages.getString("codec")}: ${audioStream.codec} | ${messages.getString("taxa_amostragem")}: ${audioStream.sampleRate} Hz | ${
                messages.getString("canais")
            }: ${audioStream.channels} | ${messages.getString("taxa_bits")}: $formattedBitRate kb/s"
        logger.debug("Created checkbox with text: \"$checkboxText\"")
        return JCheckBox(checkboxText)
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
        val formattedTitle = MessageFormat.format(title, file.name)
        logger.debug("Showing panel in dialog. Title: '$formattedTitle'")
        dialog.title = formattedTitle
        panelHolder.removeAll()
        panelHolder.add(panel, BorderLayout.CENTER)

        val buttonPanel =
            JPanel(FlowLayout(FlowLayout.RIGHT)).apply {
                backButtonText?.let {
                    add(JButton(it).apply { addActionListener { backButtonAction?.invoke() } })
                }
                nextButtonText?.let {
                    add(JButton(it).apply { addActionListener { nextButtonAction?.invoke() } })
                }
                finishButtonText?.let {
                    add(
                        JButton(it).apply {
                            addActionListener { finishButtonAction?.invoke() }
                        }
                    )
                }
            }

        panelHolder.add(buttonPanel, BorderLayout.SOUTH)
        panelHolder.revalidate()
        panelHolder.repaint()

        val maxPanelWidth = panel.preferredSize.width
        val maxButtonWidth = buttonPanel.preferredSize.width
        val maxWidth = maxOf(maxPanelWidth, maxButtonWidth)

        dialog.setSize(maxWidth + 40, dialog.preferredSize.height) // Add some padding
        dialog.pack()
        dialog.setLocationRelativeTo(null)
    }

    override fun selectComparisonMethod(availableMethods: Array<String>): String {
        logger.info(
            "Asking user to select a comparison method from: ${availableMethods.joinToString()}"
        )
        val result =
            JOptionPane.showInputDialog(
                null,
                messages.getString("selecione_metodo_comparacao"),
                messages.getString("selecao_metodo"),
                JOptionPane.PLAIN_MESSAGE,
                null,
                availableMethods,
                availableMethods.getOrNull(0)
            ) as?
                    String

        if (result == null) {
            logger.info("User cancelled comparison method selection.")
            throw OperationCancelledException("Comparison method selection cancelled.")
        }

        logger.info("User selected comparison method: '$result'")
        return result
    }

    override fun selectVideoStream(file1: File, file2: File): File {
        logger.info(
            "Asking user to select the main video stream between '${file1.name}' and '${file2.name}'."
        )
        val options = arrayOf(file1.name, file2.name)
        val option = showOptionDialog(messages.getString("selecione_fluxo_video"), options)
        return when (option) {
            0 -> file1
            1 -> file2
            else -> {
                logger.info("User cancelled video stream selection.")
                throw OperationCancelledException("Video stream selection cancelled.")
            }
        }.also { logger.info("User selected '${it.name}' as the video source.") }
    }

    internal fun requireOptionIndex(
        selectedOptionIndex: Int,
        optionsSize: Int,
        cancellationMessage: String,
    ): Int {
        if (selectedOptionIndex !in 0 until optionsSize) {
            throw OperationCancelledException(cancellationMessage)
        }
        return selectedOptionIndex
    }

    internal fun <T> requireSelection(value: T?, cancellationMessage: String): T {
        return value ?: throw OperationCancelledException(cancellationMessage)
    }
}
