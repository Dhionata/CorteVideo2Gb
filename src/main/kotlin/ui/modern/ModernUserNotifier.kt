package ui.modern

import audio.adjust.AudioAdjustmentData
import com.formdev.flatlaf.FlatDarkLaf
import data.Message
import data.streams.audio.AudioStream
import java.awt.BorderLayout
import java.awt.Component
import java.awt.FlowLayout
import java.awt.GridLayout
import java.awt.Image
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.text.MessageFormat
import java.util.*
import javax.imageio.ImageIO
import javax.swing.*
import kotlin.system.exitProcess
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

class ModernUserNotifier(private val messages: ResourceBundle = Message().messages) : UserNotifier {

    companion object {
        private val logger = LoggerFactory.getLogger(ModernUserNotifier::class.java)
    }

    init {
        try {
            FlatDarkLaf.setup()
            UIManager.put("Button.arc", 999)
            UIManager.put("Component.arc", 999)
            UIManager.put("ProgressBar.arc", 999)
            UIManager.put("TextComponent.arc", 999)
            logger.info("FlatLaf Dark Look and Feel set successfully.")
        } catch (e: Exception) {
            logger.error("Failed to set FlatLaf Look and Feel: ${e.message}", e)
        }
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
                        JOptionPane.QUESTION_MESSAGE,
                )
        val result = option == JOptionPane.YES_OPTION
        logger.info("User chose to run again: $result (raw option: $option)")
        return result
    }

    private fun loadIcon(name: String): ImageIcon? {
        return try {
            val resource = javaClass.getResource("/icons/$name.png")
            if (resource != null) {
                val image = javax.imageio.ImageIO.read(resource)
                val scaledImage = image.getScaledInstance(64, 64, java.awt.Image.SCALE_SMOOTH)
                ImageIcon(scaledImage)
            } else {
                logger.warn("Icon not found: $name.png")
                null
            }
        } catch (e: Exception) {
            logger.error("Error loading icon: $name", e)
            null
        }
    }

    override fun option(): Int {
        val dialog = JDialog(null as JFrame?, messages.getString("opcoes"), true)
        dialog.layout = GridLayout(3, 3, 10, 10)
        dialog.defaultCloseOperation = JDialog.DISPOSE_ON_CLOSE

        var selectedOption = -1

        data class MenuOptionItem(val text: String, val iconName: String, val hint: String)

        val options =
                listOf(
                        MenuOptionItem(
                                messages.getString("dividir"),
                                "cut",
                                messages.getString("dividir_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("mesclar"),
                                "merge",
                                messages.getString("mesclar_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("unir"),
                                "join",
                                messages.getString("unir_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("legenda"),
                                "subtitle",
                                messages.getString("legenda_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("atrasar/adiantar"),
                                "audio",
                                messages.getString("atrasar_adiantar_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("reencodar"),
                                "recode",
                                messages.getString("reencodar_hint")
                        ),
                        MenuOptionItem(
                                ".any -> .mp4",
                                "extension",
                                messages.getString("extension_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("calcular_qualidade"),
                                "extension",
                                messages.getString("calcular_qualidade_hint")
                        ),
                        MenuOptionItem(
                                messages.getString("converter_para_mp4"),
                                "recode",
                                messages.getString("converter_para_mp4_hint")
                        )
                )

        options.forEachIndexed { index, item ->
            val button = JButton(item.text)
            button.icon = loadIcon(item.iconName)
            button.horizontalTextPosition = SwingConstants.CENTER
            button.verticalTextPosition = SwingConstants.BOTTOM
            button.toolTipText = item.hint
            button.addActionListener {
                selectedOption = index
                dialog.dispose()
            }
            dialog.add(button)
        }

        dialog.pack()
        dialog.setLocationRelativeTo(null)
        dialog.isVisible = true

        if (selectedOption == -1) {
            logger.warn("User closed the option dialog window. Exiting.")
            exitProcess(0)
        }

        logger.info("User selected option index: $selectedOption")
        return selectedOption
    }

    override fun smallFile(): Int {
        val options = arrayOf(messages.getString("outro_arquivo"), messages.getString("encerrar"))
        return JOptionPane.showOptionDialog(
                null,
                messages.getString("arquivo_pequeno"),
                messages.getString("opcoes"),
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]
        )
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
                        JOptionPane.QUESTION_MESSAGE,
                        null,
                        availableCodecs,
                        availableCodecs.getOrNull(0)
                ) as?
                        String

        if (result == null) {
            logger.warn("User cancelled codec selection. Exiting.")
            exitProcess(0)
        }

        logger.info("User selected codec: '$result'")
        return result
    }

    override fun selectAudioStreams(
            audioStreams1: List<AudioStream>,
            audioStreams2: List<AudioStream>,
            file1: File,
            file2: File,
    ): List<Pair<File, AudioStream>> {
        logger.info(
                "Starting audio stream selection for file1='${file1.name}' and file2='${file2.name}'."
        )
        val selectedStreams = mutableListOf<Pair<File, AudioStream>>()

        val panel1 = createStreamSelectionPanel(audioStreams1)
        val panel2 = createStreamSelectionPanel(audioStreams2)

        val panelHolder = JPanel(BorderLayout())
        val dialog =
                JDialog(null as JFrame?, true).apply {
                    layout = BorderLayout()
                    isResizable = false
                    setLocationRelativeTo(null)
                    addWindowListener(
                            object : WindowAdapter() {
                                override fun windowClosing(e: WindowEvent) {
                                    logger.warn(
                                            "User closed the audio stream selection dialog. Exiting."
                                    )
                                    exitProcess(0)
                                }
                            }
                    )
                }
        dialog.add(panelHolder, BorderLayout.CENTER)

        fun showFirstPanel() {
            showPanel(
                    dialog,
                    panelHolder,
                    panel1.panel,
                    file1,
                    messages.getString("selecione_streams_audio"),
                    nextButtonText = messages.getString("avancar"),
                    nextButtonAction = {
                        showPanel(
                                dialog,
                                panelHolder,
                                panel2.panel,
                                file2,
                                messages.getString("selecione_streams_audio"),
                                backButtonText = messages.getString("voltar"),
                                backButtonAction = { showFirstPanel() },
                                finishButtonText = messages.getString("concluir"),
                                finishButtonAction = {
                                    panel1.checkboxes.forEachIndexed { index, checkbox ->
                                        if (checkbox.isSelected)
                                                selectedStreams.add(file1 to audioStreams1[index])
                                    }
                                    panel2.checkboxes.forEachIndexed { index, checkbox ->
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

        logger.info("Final selected audio streams: ${selectedStreams.size} stream(s).")
        return selectedStreams
    }

    data class StreamSelectionPanel(val panel: JPanel, val checkboxes: List<JCheckBox>)

    private fun createStreamSelectionPanel(audioStreams: List<AudioStream>): StreamSelectionPanel {
        val panel = JPanel().apply { layout = BoxLayout(this, BoxLayout.Y_AXIS) }
        val checkboxes =
                audioStreams.map { stream -> createCheckbox(stream).also { panel.add(it) } }
        return StreamSelectionPanel(panel, checkboxes)
    }

    override fun adjustAudioStreams(
            audioStreams: List<AudioStream>,
    ): AudioAdjustmentData {
        logger.info("Starting audio adjustment dialog for ${audioStreams.size} streams.")
        if (audioStreams.isEmpty()) {
            val errorMessage = messages.getString("no_audio_streams_found")
            showError(errorMessage)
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

        val adjustmentField = JTextField(10)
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
                }

        val mainPanel =
                JPanel().apply {
                    layout = BoxLayout(this, BoxLayout.Y_AXIS)
                    add(panel)
                    add(Box.createVerticalStrut(10))
                    add(adjustmentPanel)
                    add(Box.createVerticalStrut(10))
                    add(radioPanel)
                }

        val result =
                JOptionPane.showConfirmDialog(
                        null,
                        mainPanel,
                        messages.getString("ajustar_fluxos_de_audio"),
                        JOptionPane.OK_CANCEL_OPTION,
                        JOptionPane.PLAIN_MESSAGE
                )

        if (result != JOptionPane.OK_OPTION) {
            logger.warn("User cancelled audio adjustment. Exiting.")
            exitProcess(0)
        }

        val selectedStreams =
                checkboxes.mapIndexedNotNull { index, checkbox ->
                    if (checkbox.isSelected) audioStreams[index] else null
                }
        val adjustmentValue = adjustmentField.text.toDoubleOrNull()

        if (adjustmentValue == null || adjustmentValue <= 0) {
            showError(messages.getString("valor_valido"))
            return adjustAudioStreams(audioStreams)
        }

        val isAdvance = advanceRadio.isSelected
        return AudioAdjustmentData(selectedStreams, adjustmentValue, isAdvance)
    }

    override fun confirmation(message: String): Boolean {
        logger.info("Asking user for confirmation: '$message'")
        val result =
                JOptionPane.showConfirmDialog(
                        null,
                        message,
                        messages.getString("deseja_instalar"),
                        JOptionPane.YES_NO_OPTION
                )

        if (result == JOptionPane.CLOSED_OPTION) {
            logger.warn("User closed confirmation dialog. Exiting.")
            exitProcess(0)
        }

        return result == JOptionPane.YES_OPTION
    }

    override fun expectedSize(): Double? {
        var result: String?
        do {
            logger.info("Asking user for desired size in GB.")
            result = JOptionPane.showInputDialog(null, messages.getString("tamanho_desejado"))

            if (result == null) {
                logger.warn("User cancelled 'expected size' input. Exiting.")
                exitProcess(0)
            }

            if (result.isBlank()) {
                return null
            }

            val size = result.toDoubleOrNull()
            if (size == null || size <= 0) {
                showWarning(messages.getString("numero_valido"))
                continue
            }

            return size
        } while (true)
    }

    override fun whichExtension(original: String): String {
        logger.info("Asking user for desired extension.")
        val result =
                JOptionPane.showInputDialog(
                        null,
                        """${messages.getString("extensao_desejada_descricao")}
Original: $original""",
                        messages.getString("extensao_desejada"),
                        JOptionPane.QUESTION_MESSAGE
                )

        if (result == null) {
            logger.warn("User cancelled 'which extension' input. Exiting.")
            exitProcess(0)
        }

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

        dialog.pack()
        dialog.setLocationRelativeTo(null)
    }

    override fun selectComparisonMethod(availableMethods: Array<String>): String {
        logger.info("Asking user to select a comparison method.")
        val result =
                JOptionPane.showInputDialog(
                        null,
                        messages.getString("selecione_metodo_comparacao"),
                        messages.getString("selecao_metodo"),
                        JOptionPane.QUESTION_MESSAGE,
                        null,
                        availableMethods,
                        availableMethods.getOrNull(0)
                ) as?
                        String

        if (result == null) {
            logger.warn("User cancelled comparison method selection. Exiting.")
            exitProcess(0)
        }

        return result
    }

    override fun selectVideoStream(file1: File, file2: File): File {
        logger.info("Asking user to select the main video stream.")
        val options = arrayOf(file1.name, file2.name)
        val option =
                JOptionPane.showOptionDialog(
                        null,
                        messages.getString("selecione_fluxo_video"),
                        messages.getString("selecione_fluxo_video"),
                        JOptionPane.DEFAULT_OPTION,
                        JOptionPane.QUESTION_MESSAGE,
                        null,
                        options,
                        options[0]
                )

        return when (option) {
            0 -> file1
            1 -> file2
            else -> {
                logger.warn("User cancelled video stream selection. Exiting.")
                exitProcess(0)
            }
        }
    }
}
