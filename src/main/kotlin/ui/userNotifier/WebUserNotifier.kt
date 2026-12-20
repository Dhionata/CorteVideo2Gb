package ui.userNotifier

import audio.adjust.AudioAdjustmentData
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import data.Message
import data.fileUtilities.SystemFileOpener
import data.streams.audio.AudioStream
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.awt.*
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URI
import java.security.SecureRandom
import java.text.MessageFormat
import java.util.*
import java.util.Timer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import javax.swing.*
import javax.swing.border.EmptyBorder

/**
 * Shared state object holding command progress, updated by WebProgress and
 * consumed by the WebUserNotifier embedded server.
 */
object WebProgressState {
    @Volatile
    var active: Boolean = false

    @Volatile
    var progress: Double = 0.0

    @Volatile
    var estimatedTimeRemaining: Double = 0.0

    @Volatile
    var wasCancelled: Boolean = false

    @Volatile
    var currentProcess: Process? = null

    // Input gathering phase
    @Volatile
    var gatheringInputs: Boolean = false

    // Completion state
    @Volatile
    var completed: Boolean = false

    @Volatile
    var completionMessage: String = ""

    @Volatile
    var generatedFile: File? = null
}

/**
 * Web-based implementation of [UserNotifier] that implements the interface directly
 * and delegates auxiliary dialogs to an internal [JOptionPaneUserNotifier] instance.
 * It opens a local, modern Web-based dashboard in the browser.
 */
class WebUserNotifier(private val messages: ResourceBundle = Message().messages) : UserNotifier {

    companion object {
        private val logger = LoggerFactory.getLogger(WebUserNotifier::class.java)
        private const val API_TOKEN_BYTES = 32

        private fun createApiToken(): String {
            val bytes = ByteArray(API_TOKEN_BYTES)
            SecureRandom().nextBytes(bytes)
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
        }
    }

    private val apiToken: String = createApiToken()
    private val server: HttpServer = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0)
    private val port: Int = server.address.port
    private var currentLatch: CountDownLatch? = null
    private var completionLatch: CountDownLatch? = null
    private var selectedOption: Int = -1
    private var browserOpened = false

    @Volatile
    private var isShuttingDown: Boolean = false
    private val shutdownTimer = Timer("ShutdownTimer", true)

    init {
        logger.info("Initializing long-running WebUserNotifier server on port $port...")
        setupServerContexts()
        server.executor = Executors.newSingleThreadExecutor()
        server.start()
        logger.info("WebUserNotifier server successfully running on http://localhost:$port")
    }

    private fun shutdownBackend() {
        logger.info("Executando encerramento limpo do backend...")
        try {
            WebProgressState.currentProcess?.destroy()
        } catch (e: Exception) {
            logger.error("Erro ao destruir processo em execucao: {}", e.message)
        }
        System.exit(0)
    }

    private fun cancelShutdown() {
        isShuttingDown = false
    }

    override fun showError(message: String) {
        logger.error("Showing error dialog: {}", message)
        JOptionPane.showMessageDialog(
            null, message, messages.getString("erro"), JOptionPane.ERROR_MESSAGE
        )
    }

    override fun showWarning(message: String) {
        logger.warn("Showing warning dialog: {}", message)
        JOptionPane.showMessageDialog(
            null, message, messages.getString("atencao"), JOptionPane.WARNING_MESSAGE
        )
    }

    override fun again(): Boolean {
        logger.info("Asking user 'Do you want to do another operation?'")
        val option = JOptionPane.showConfirmDialog(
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

        val checkboxes1 = audioStreams1.map { stream -> createCheckbox(stream).also { panel1.add(it) } }
        val checkboxes2 = audioStreams2.map { stream -> createCheckbox(stream).also { panel2.add(it) } }

        val panelHolder = JPanel(BorderLayout())
        var cancelled = false
        val dialog = JDialog(null as JFrame?, true).apply {
            layout = BorderLayout()
            isResizable = false
            setLocationRelativeTo(null)
            addWindowListener(object : WindowAdapter() {
                override fun windowClosing(e: WindowEvent) {
                    logger.info("User closed the audio stream selection dialog.")
                    cancelled = true
                    dispose()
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
                                if (checkbox.isSelected) selectedStreams.add(file1 to audioStreams1[index])
                            }
                            checkboxes2.forEachIndexed { index, checkbox ->
                                if (checkbox.isSelected) selectedStreams.add(file2 to audioStreams2[index])
                            }
                            dialog.dispose()
                        })
                })
        }

        showFirstPanel()
        dialog.isVisible = true

        if (cancelled) {
            throw OperationCancelledException("Audio stream selection cancelled.")
        }

        logger.info("Final selected audio streams: ${selectedStreams.size} stream(s).")
        selectedStreams.forEach { [file, stream] ->
            logger.debug("Selected: ${file.name} - Stream Index: ${stream.index}")
        }
        return selectedStreams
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
        val result = JOptionPane.showInputDialog(
            null,
            "${messages.getString("selecionar_codec")}",
            "${messages.getString("selecao_de_codec")}",
            JOptionPane.PLAIN_MESSAGE,
            null,
            availableCodecs,
            availableCodecs.getOrNull(0)
        ) as? String

        if (result == null) {
            logger.info("User cancelled codec selection.")
        }

        val codec = requireSelection(result, "Codec selection cancelled.")
        logger.info("User selected codec: '$codec'")
        return codec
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

        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            alignmentX = Component.LEFT_ALIGNMENT
        }
        val checkboxes = audioStreams.map { stream ->
            createCheckbox(stream).apply {
                alignmentX = Component.LEFT_ALIGNMENT
                panel.add(this)
            }
        }
        panel.maximumSize = panel.preferredSize

        val adjustmentField = JTextField(10).apply { maximumSize = preferredSize }
        val adjustmentPanel = JPanel().apply {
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
            logger.info("User cancelled audio adjustment.")
            throw OperationCancelledException("Audio adjustment cancelled.")
        }

        val selectedStreams = checkboxes.mapIndexedNotNull { index, checkbox ->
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
        val result = JOptionPane.showConfirmDialog(
            null, message, messages.getString("deseja_instalar"), JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE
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
            result = JOptionPane.showInputDialog(
                null, messages.getString("tamanho_desejado"), "Input", JOptionPane.PLAIN_MESSAGE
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
        val result = JOptionPane.showInputDialog(
            null, """${messages.getString("extensao_desejada_descricao")}
Original: $original""", messages.getString("extensao_desejada"), JOptionPane.PLAIN_MESSAGE
        )

        if (result == null) {
            logger.info("User cancelled desired extension input.")
            throw OperationCancelledException("Desired extension input cancelled.")
        }

        logger.info("User entered desired extension: '$result'")
        return result
    }

    override fun selectComparisonMethod(availableMethods: Array<String>): String {
        logger.info(
            "Asking user to select a comparison method from: ${availableMethods.joinToString()}"
        )
        val result = JOptionPane.showInputDialog(
            null,
            messages.getString("selecione_metodo_comparacao"),
            messages.getString("selecao_metodo"),
            JOptionPane.PLAIN_MESSAGE,
            null,
            availableMethods,
            availableMethods.getOrNull(0)
        ) as? String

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

    private fun showOptionDialog(
        message: String? = "",
        options: Array<String>,
        tooltips: Array<String>? = null,
    ): Int {
        logger.info(
            "Showing option dialog with message: '$message' and options: ${options.joinToString()}"
        )
        ToolTipManager.sharedInstance().initialDelay = 500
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
            JButton(optionText).apply {
                alignmentX = Component.CENTER_ALIGNMENT
                if (tooltips != null && index < tooltips.size) {
                    toolTipText = tooltips[index]
                }
                addActionListener {
                    selectedOptionIndex = index
                    dialog.dispose()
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

        dialog.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(e: WindowEvent?) {
                logger.info("User closed the option dialog window.")
                selectedOptionIndex = -1
                dialog.dispose()
            }
        })

        dialog.isVisible = true
        ownerFrame.dispose()

        requireOptionIndex(selectedOptionIndex, options.size, "Option dialog cancelled.")

        val chosenOptionText = if (selectedOptionIndex in options.indices) options[selectedOptionIndex]
        else "N/A (Closed)"
        logger.info("User chose option index: $selectedOptionIndex ('$chosenOptionText')")
        return selectedOptionIndex
    }

    private fun createCheckbox(audioStream: AudioStream): JCheckBox {
        val intBitrate = audioStream.bitrate?.toIntOrNull()
        val formattedBitRate = if (intBitrate != null && intBitrate > 1000) (intBitrate / 1000).toString()
        else audioStream.bitrate ?: "N/A"

        val langOrTitle = if (audioStream.language != null && audioStream.language != "Unknown") {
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

        val buttonPanel = JPanel(FlowLayout(FlowLayout.RIGHT)).apply {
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
                    })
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

    private fun requireOptionIndex(
        selectedOptionIndex: Int,
        optionsSize: Int,
        cancellationMessage: String,
    ): Int {
        if (selectedOptionIndex !in 0 until optionsSize) {
            throw OperationCancelledException(cancellationMessage)
        }
        return selectedOptionIndex
    }

    private fun <T> requireSelection(value: T?, cancellationMessage: String): T {
        return value ?: throw OperationCancelledException(cancellationMessage)
    }

    private fun applySecurityHeaders(exchange: HttpExchange) {
        exchange.responseHeaders.set("Cache-Control", "no-store, no-cache, must-revalidate")
        exchange.responseHeaders.set("Pragma", "no-cache")
        exchange.responseHeaders.set("X-Content-Type-Options", "nosniff")
        exchange.responseHeaders.set("X-Frame-Options", "DENY")
        exchange.responseHeaders.set("Referrer-Policy", "no-referrer")
    }

    private fun rejectRequest(exchange: HttpExchange, status: Int, allow: String? = null) {
        applySecurityHeaders(exchange)
        if (allow != null) {
            exchange.responseHeaders.set("Allow", allow)
        }
        exchange.sendResponseHeaders(status, -1)
        exchange.close()
    }

    private fun requireApiRequest(exchange: HttpExchange, expectedMethod: String): Boolean {
        val suppliedToken = exchange.requestHeaders.getFirst("X-CorteVideo-Token")
        if (suppliedToken == null || !java.security.MessageDigest.isEqual(
                suppliedToken.toByteArray(Charsets.UTF_8), apiToken.toByteArray(Charsets.UTF_8)
            )
        ) {
            logger.warn("Rejected unauthenticated Web API request to ${exchange.requestURI.path}")
            rejectRequest(exchange, 403)
            return false
        }

        if (exchange.requestMethod != expectedMethod) {
            rejectRequest(exchange, 405, expectedMethod)
            return false
        }
        return true
    }

    private fun sendTextResponse(
        exchange: HttpExchange,
        status: Int,
        contentType: String,
        body: String,
    ) {
        val responseBytes = body.toByteArray(Charsets.UTF_8)
        applySecurityHeaders(exchange)
        exchange.responseHeaders.set("Content-Type", contentType)
        exchange.sendResponseHeaders(status, responseBytes.size.toLong())
        exchange.responseBody.use { it.write(responseBytes) }
    }

    private fun setupServerContexts() {
        // Main HTML dashboard context
        server.createContext("/") { exchange ->
            if (exchange.requestURI.path != "/") {
                rejectRequest(exchange, 404)
                return@createContext
            }
            if (exchange.requestMethod != "GET") {
                rejectRequest(exchange, 405, "GET")
                return@createContext
            }
            cancelShutdown()

            var html = getHtmlTemplate()
            html = html.replace("{{api_token}}", apiToken)
            html = html.replace("{{opcoes}}", messages.getString("opcoes"))
            html = html.replace("{{cancelar}}", messages.getString("cancelar"))

            // Options
            html = html.replace("{{dividir}}", messages.getString("dividir"))
            html = html.replace("{{mesclar}}", messages.getString("mesclar"))
            html = html.replace("{{unir}}", messages.getString("unir"))
            html = html.replace("{{legenda}}", messages.getString("legenda"))
            html = html.replace("{{atrasar_adiantar}}", messages.getString("atrasar/adiantar"))
            html = html.replace("{{reencodar}}", messages.getString("reencodar"))
            html = html.replace("{{calcular_qualidade}}", messages.getString("calcular_qualidade"))
            html = html.replace("{{converter_para_mp4}}", messages.getString("converter_para_mp4"))
            html = html.replace("{{dovi_to_hdr10plus}}", messages.getString("dovi_to_hdr10plus"))
            html = html.replace("{{dovi_to_hdr10plus_dynamic}}", messages.getString("dovi_to_hdr10plus_dynamic"))
            html = html.replace("{{remove_dovi_keep_hdr10plus}}", messages.getString("remove_dovi_keep_hdr10plus"))
            html = html.replace("{{baixar_m3u8}}", messages.getString("baixar_m3u8"))

            // Hints
            html = html.replace("{{dividir_hint}}", messages.getString("dividir_hint").replace("\n", "<br>"))
            html = html.replace("{{mesclar_hint}}", messages.getString("mesclar_hint").replace("\n", "<br>"))
            html = html.replace("{{unir_hint}}", messages.getString("unir_hint").replace("\n", "<br>"))
            html = html.replace("{{legenda_hint}}", messages.getString("legenda_hint").replace("\n", "<br>"))
            html = html.replace("{{atrasar_adiantar_hint}}", messages.getString("atrasar_adiantar_hint").replace("\n", "<br>"))
            html = html.replace("{{reencodar_hint}}", messages.getString("reencodar_hint").replace("\n", "<br>"))
            html = html.replace("{{extension_hint}}", messages.getString("extension_hint").replace("\n", "<br>"))
            html = html.replace("{{calcular_qualidade_hint}}", messages.getString("calcular_qualidade_hint").replace("\n", "<br>"))
            html = html.replace("{{converter_para_mp4_hint}}", messages.getString("converter_para_mp4_hint").replace("\n", "<br>"))
            html = html.replace("{{dovi_to_hdr10plus_hint}}", messages.getString("dovi_to_hdr10plus_hint").replace("\n", "<br>"))
            html = html.replace("{{dovi_to_hdr10plus_dynamic_hint}}", messages.getString("dovi_to_hdr10plus_dynamic_hint").replace("\n", "<br>"))
            html = html.replace("{{remove_dovi_keep_hdr10plus_hint}}", messages.getString("remove_dovi_keep_hdr10plus_hint").replace("\n", "<br>"))
            html = html.replace("{{baixar_m3u8_hint}}", messages.getString("baixar_m3u8_hint").replace("\n", "<br>"))

            sendTextResponse(exchange, 200, "text/html; charset=UTF-8", html)
        }

        // Favicon endpoints (SVG vector + multi-resolution ICO)
        server.createContext("/favicon.svg") { exchange ->
            val bytes = ui.AppWindowIconLoader.loadFaviconSvgBytes()
            if (bytes == null) {
                rejectRequest(exchange, 404)
                return@createContext
            }
            exchange.responseHeaders.set("Content-Type", "image/svg+xml; charset=UTF-8")
            exchange.responseHeaders.set("Cache-Control", "public, max-age=86400")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.createContext("/favicon.ico") { exchange ->
            val bytes = ui.AppWindowIconLoader.loadFaviconIcoBytes()
            if (bytes == null) {
                rejectRequest(exchange, 404)
                return@createContext
            }
            exchange.responseHeaders.set("Content-Type", "image/x-icon")
            exchange.responseHeaders.set("Cache-Control", "public, max-age=86400")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }

        // Selection API context
        server.createContext("/api/select-option") { exchange ->
            if (!requireApiRequest(exchange, "POST")) return@createContext
            cancelShutdown()
            val query = exchange.requestURI.query
            val id = query?.split("=")?.getOrNull(1)?.toIntOrNull()
            if (id != null) {
                selectedOption = id
                if (id != -1) {
                    WebProgressState.gatheringInputs = true
                }
                currentLatch?.countDown()
            }
            sendTextResponse(exchange, 200, "text/plain; charset=UTF-8", "OK")
        }

        // Progress API context
        server.createContext("/api/progress") { exchange ->
            if (!requireApiRequest(exchange, "GET")) return@createContext
            cancelShutdown()
            val responseJson = buildJsonObject {
                put("active", WebProgressState.active)
                put("progress", WebProgressState.progress)
                put("estimatedTimeRemaining", WebProgressState.estimatedTimeRemaining)
                put("completed", WebProgressState.completed)
                put("completionMessage", WebProgressState.completionMessage)
                put("hasGeneratedFile", WebProgressState.generatedFile != null)
                put("gatheringInputs", WebProgressState.gatheringInputs)
            }.toString()
            sendTextResponse(exchange, 200, "application/json; charset=UTF-8", responseJson)
        }

        // Cancel Progress API context
        server.createContext("/api/cancel-progress") { exchange ->
            if (!requireApiRequest(exchange, "POST")) return@createContext
            cancelShutdown()
            WebProgressState.wasCancelled = true
            WebProgressState.currentProcess?.destroy()
            logger.info("Process cancelled by user from Web UI.")
            sendTextResponse(exchange, 200, "text/plain; charset=UTF-8", "OK")
        }

        // Open Generated Folder API context
        server.createContext("/api/open-folder") { exchange ->
            if (!requireApiRequest(exchange, "POST")) return@createContext
            cancelShutdown()
            val file = WebProgressState.generatedFile
            if (file != null && file.exists()) {
                try {
                    SystemFileOpener.open(file)
                    logger.info("Opened folder or file path: ${file.absolutePath}")
                } catch (e: Exception) {
                    logger.error("Failed to open folder/file path", e)
                }
            }
            sendTextResponse(exchange, 200, "text/plain; charset=UTF-8", "OK")
        }

        // Dismiss Completion view context
        server.createContext("/api/dismiss-completion") { exchange ->
            if (!requireApiRequest(exchange, "POST")) return@createContext
            cancelShutdown()
            WebProgressState.completed = false
            WebProgressState.completionMessage = ""
            WebProgressState.generatedFile = null

            // Unblock the main execution thread waiting for showInfo acknowledgment
            completionLatch?.countDown()

            sendTextResponse(exchange, 200, "text/plain; charset=UTF-8", "OK")
        }

        // Logs API context
        server.createContext("/api/logs") { exchange ->
            if (!requireApiRequest(exchange, "GET")) return@createContext
            cancelShutdown()
            val logFile = File("logs/application.log")
            val content = if (logFile.exists()) {
                logFile.readLines().takeLast(300).joinToString("\n")
            } else {
                "Logs do aplicativo indisponíveis ou arquivo logs/application.log não encontrado."
            }
            sendTextResponse(exchange, 200, "text/plain; charset=UTF-8", content)
        }

        // Shutdown API context
        server.createContext("/api/shutdown") { exchange ->
            if (!requireApiRequest(exchange, "POST")) return@createContext
            cancelShutdown()
            logger.info("Chamada para fechar o backend recebida da aba do navegador.")
            isShuttingDown = true
            shutdownTimer.schedule(object : TimerTask() {
                override fun run() {
                    if (isShuttingDown) {
                        logger.info("Encerrando backend apos o fechamento da aba.")
                        shutdownBackend()
                    }
                }
            }, 1500)

            sendTextResponse(exchange, 200, "text/plain; charset=UTF-8", "OK")
        }
    }

    override fun option(): Int {
        logger.info("Opening Web option menu. Awaiting choice...")

        // Reset states for the new operation cycle
        WebProgressState.gatheringInputs = false
        WebProgressState.active = false
        WebProgressState.completed = false
        WebProgressState.wasCancelled = false
        WebProgressState.generatedFile = null

        selectedOption = -1
        val latch = CountDownLatch(1)
        currentLatch = latch

        // Open browser ONLY on the first menu request to prevent duplicate tabs on loop restarts
        if (!browserOpened) {
            try {
                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                    Desktop.getDesktop().browse(URI("http://localhost:$port"))
                } else {
                    val rt = Runtime.getRuntime()
                    val url = "http://localhost:$port"
                    val os = System.getProperty("os.name").lowercase()
                    if (os.contains("win")) {
                        rt.exec(arrayOf("cmd.exe", "/c", "start", url))
                    } else if (os.contains("mac")) {
                        rt.exec(arrayOf("open", url))
                    } else {
                        rt.exec(arrayOf("xdg-open", url))
                    }
                }
                browserOpened = true
            } catch (e: Exception) {
                logger.error("Failed to open default system browser", e)
            }
        } else {
            logger.info("Browser already opened once. Directing user to the open tab.")
        }

        latch.await()
        currentLatch = null

        if (selectedOption == -1) {
            throw OperationCancelledException("Operação cancelada pelo usuário no menu web.")
        }

        // We are now gathering files/inputs, set the state so Web UI hides options and waits
        WebProgressState.gatheringInputs = true
        return selectedOption
    }

    override fun showInfo(message: String) {
        logger.info("Web notifier showing completion info: $message")
        WebProgressState.gatheringInputs = false
        WebProgressState.completionMessage = message
        WebProgressState.completed = true

        val latch = CountDownLatch(1)
        completionLatch = latch

        // Block execution thread, acting as a modal dialog, until user dismisses it in web interface
        latch.await()
        completionLatch = null
    }

    private fun getHtmlTemplate(): String {
        return """
            <!DOCTYPE html>
            <html lang="pt-BR">
            <head>
                <meta charset="UTF-8">
                <title>CorteVideo2Gb - Painel</title>
                <link rel="icon" type="image/svg+xml" href="/favicon.svg">
                <link rel="icon" type="image/x-icon" href="/favicon.ico">
                <link rel="preconnect" href="https://fonts.googleapis.com">
                <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
                <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800&display=swap" rel="stylesheet">
                <style>
                    body {
                        background-color: #000000;
                        color: #ffffff;
                        font-family: 'Inter', -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                        margin: 0;
                        padding: 0;
                        overflow-x: hidden;
                    }
                    .container {
                        max-width: 1000px;
                        margin: 0 auto;
                        padding: 50px 25px;
                    }
                    .header {
                        display: flex;
                        justify-content: space-between;
                        align-items: center;
                        margin-bottom: 50px;
                        border-bottom: 1px solid #161616;
                        padding-bottom: 25px;
                    }
                    .header-info h1 {
                        font-size: 30px;
                        font-weight: 800;
                        margin: 0;
                        letter-spacing: -0.5px;
                        background: linear-gradient(to right, #ffffff, #888888);
                        -webkit-background-clip: text;
                        -webkit-text-fill-color: transparent;
                    }
                    .header-info p {
                        color: #666666;
                        margin: 6px 0 0 0;
                        font-size: 15px;
                    }
                    .log-btn {
                        background-color: #0d0d0d;
                        border: 1px solid #222222;
                        color: #ffffff;
                        padding: 10px 20px;
                        font-size: 14px;
                        font-weight: 600;
                        cursor: pointer;
                        border-radius: 4px;
                        transition: all 0.2s;
                        display: flex;
                        align-items: center;
                        gap: 10px;
                    }
                    .log-btn:hover {
                        background-color: #ffffff;
                        color: #000000;
                        border-color: #ffffff;
                    }
                    .grid {
                        display: grid;
                        grid-template-columns: repeat(3, 1fr);
                        gap: 20px;
                        margin-bottom: 50px;
                    }
                    .card {
                        background-color: #0a0a0a;
                        border: 1px solid #161616;
                        border-radius: 6px;
                        padding: 30px 20px;
                        text-align: center;
                        cursor: pointer;
                        position: relative;
                        overflow: hidden;
                        transition: all 0.25s cubic-bezier(0.4, 0, 0.2, 1);
                        display: flex;
                        flex-direction: column;
                        align-items: center;
                        justify-content: center;
                        min-height: 150px;
                    }
                    .card:hover {
                        background-color: #121212;
                        border-color: #ffffff;
                        transform: translateY(-2px);
                    }
                    .card .icon {
                        margin-bottom: 15px;
                        color: #888888;
                        transition: all 0.25s;
                    }
                    .card:hover .icon {
                        color: #ffffff;
                        transform: scale(1.1);
                    }
                    .card .title {
                        font-size: 15px;
                        font-weight: 700;
                        color: #dddddd;
                        transition: color 0.2s;
                    }
                    .card:hover .title {
                        color: #ffffff;
                    }
                    .hint-overlay {
                        position: absolute;
                        top: 0;
                        left: 0;
                        width: 100%;
                        height: 100%;
                        background-color: rgba(0, 0, 0, 0.97);
                        opacity: 0;
                        pointer-events: none;
                        transition: opacity 0.2s ease;
                        display: flex;
                        align-items: center;
                        justify-content: center;
                        padding: 15px;
                        box-sizing: border-box;
                    }
                    .card:hover .hint-overlay {
                        opacity: 1;
                        pointer-events: auto;
                    }
                    .hint-content {
                        font-size: 12.5px;
                        color: #aaaaaa;
                        text-align: left;
                        line-height: 1.45;
                    }
                    .footer {
                        display: flex;
                        justify-content: center;
                        margin-top: 25px;
                    }
                    .cancel-btn {
                        background-color: transparent;
                        border: 1px solid #222222;
                        color: #666666;
                        padding: 10px 30px;
                        font-size: 13px;
                        font-weight: 500;
                        cursor: pointer;
                        border-radius: 4px;
                        transition: all 0.2s;
                    }
                    .cancel-btn:hover {
                        border-color: #ff3333;
                        color: #ff3333;
                    }
                    .card.disabled {
                        opacity: 0.4;
                        cursor: not-allowed;
                    }
                    .card.disabled:hover {
                        background-color: #0a0a0a !important;
                        border-color: #161616 !important;
                        transform: none !important;
                    }
                    .card.disabled:hover .icon {
                        color: #888888 !important;
                        transform: none !important;
                    }
                    .card.disabled:hover .title {
                        color: #dddddd !important;
                    }

                    /* State Views */
                    .state-container {
                        display: none;
                        justify-content: center;
                        align-items: center;
                        height: 60vh;
                        flex-direction: column;
                    }
                    .state-title {
                        font-weight: 800;
                        letter-spacing: -0.5px;
                        margin-bottom: 20px;
                        font-size: 26px;
                        color: #ffffff;
                        text-align: center;
                        max-width: 600px;
                    }
                    .progress-bar-bg {
                        width: 100%;
                        max-width: 550px;
                        background-color: #111;
                        height: 12px;
                        border-radius: 6px;
                        overflow: hidden;
                        border: 1px solid #222;
                        margin-bottom: 15px;
                    }
                    .progress-bar-fill {
                        width: 0%;
                        height: 100%;
                        background: #ffffff;
                        transition: width 0.1s ease;
                    }
                    .progress-labels {
                        display: flex;
                        justify-content: space-between;
                        width: 100%;
                        max-width: 550px;
                        margin-bottom: 30px;
                        font-size: 14px;
                        color: #888;
                    }

                    /* Log Drawer */
                    .drawer {
                        position: fixed;
                        top: 0;
                        right: -550px;
                        width: 550px;
                        height: 100%;
                        background-color: #080808;
                        border-left: 1px solid #161616;
                        box-shadow: -10px 0 30px rgba(0, 0, 0, 0.8);
                        transition: right 0.3s cubic-bezier(0.4, 0, 0.2, 1);
                        z-index: 1000;
                        display: flex;
                        flex-direction: column;
                    }
                    .drawer.open {
                        right: 0;
                    }
                    .drawer-header {
                        padding: 20px;
                        border-bottom: 1px solid #161616;
                        display: flex;
                        justify-content: space-between;
                        align-items: center;
                    }
                    .drawer-header h3 {
                        margin: 0;
                        font-size: 16px;
                        font-weight: 700;
                        color: #ffffff;
                    }
                    .close-drawer {
                        background: transparent;
                        border: none;
                        color: #666666;
                        font-size: 22px;
                        cursor: pointer;
                        padding: 5px;
                    }
                    .close-drawer:hover {
                        color: #ffffff;
                    }
                    .terminal {
                        flex-grow: 1;
                        overflow-y: auto;
                        padding: 20px;
                        font-family: 'Fira Code', 'Courier New', Courier, monospace;
                        font-size: 11px;
                        line-height: 1.5;
                        background-color: #030303;
                        color: #999999;
                        margin: 0;
                    }
                    .log-line {
                        margin-bottom: 4px;
                        word-break: break-all;
                        white-space: pre-wrap;
                    }
                    .log-info { color: #88c0d0; }
                    .log-warn { color: #ebcb8b; }
                    .log-error { color: #bf616a; }
                </style>
            </head>
            <body>
                <div class="container">
                    <!-- Dashboard View -->
                    <div id="dashboard-view">
                        <div class="header">
                            <div class="header-info">
                                <h1>CorteVideo2Gb</h1>
                                <p>{{opcoes}}</p>
                            </div>
                            <button class="log-btn" onclick="toggleLogs()">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="16" y1="13" x2="8" y2="13"></line><line x1="16" y1="17" x2="8" y2="17"></line><polyline points="10 9 9 9 8 9"></polyline></svg>
                                Visualizar Logs
                            </button>
                        </div>

                        <div class="grid">
                            <!-- Dividir -->
                            <div class="card" onclick="selectOption(0)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="6" cy="6" r="3"></circle><circle cx="6" cy="18" r="3"></circle><line x1="20" y1="4" x2="8.12" y2="15.88"></line><line x1="14.47" y1="14.48" x2="20" y2="20"></line><line x1="8.12" y1="8.12" x2="12" y2="12"></line></svg>
                                </div>
                                <div class="title">{{dividir}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{dividir_hint}}</div>
                                </div>
                            </div>

                            <!-- Mesclar -->
                            <div class="card" onclick="selectOption(1)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M12 22V12h10M12 12L2 2M22 2L12 12"/></svg>
                                </div>
                                <div class="title">{{mesclar}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{mesclar_hint}}</div>
                                </div>
                            </div>

                            <!-- Unir -->
                            <div class="card" onclick="selectOption(2)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71"></path><path d="M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71"></path></svg>
                                </div>
                                <div class="title">{{unir}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{unir_hint}}</div>
                                </div>
                            </div>

                            <!-- Legenda -->
                            <div class="card" onclick="selectOption(3)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="18" height="18" rx="2" ry="2"></rect><line x1="7" y1="8" x2="17" y2="8"></line><line x1="7" y1="12" x2="17" y2="12"></line><line x1="7" y1="16" x2="13" y2="16"></line></svg>
                                </div>
                                <div class="title">{{legenda}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{legenda_hint}}</div>
                                </div>
                            </div>

                            <!-- Atrasar/Adiantar -->
                            <div class="card" onclick="selectOption(4)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M11 5L6 9H2v6h4l5 4V5z"></path><path d="M15.54 8.46a5 5 0 0 1 0 7.07M19.07 4.93a10 10 0 0 1 0 14.14"></path></svg>
                                </div>
                                <div class="title">{{atrasar_adiantar}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{atrasar_adiantar_hint}}</div>
                                </div>
                            </div>

                            <!-- Reencodar -->
                            <div class="card" onclick="selectOption(5)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M21.5 2v6h-6M21.34 15.57a10 10 0 1 1-.57-8.38l5.67-5.67"/></svg>
                                </div>
                                <div class="title">{{reencodar}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{reencodar_hint}}</div>
                                </div>
                            </div>

                            <!-- .any -> .mp4 -->
                            <div class="card" onclick="selectOption(6)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"></path><polyline points="14 2 14 8 20 8"></polyline><line x1="9" y1="15" x2="15" y2="15"></line></svg>
                                </div>
                                <div class="title">.any -> .mp4</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{extension_hint}}</div>
                                </div>
                            </div>

                            <!-- Calcular Qualidade -->
                            <div class="card" onclick="selectOption(7)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"></circle><path d="M12 6v6l4 2"></path></svg>
                                </div>
                                <div class="title">{{calcular_qualidade}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{calcular_qualidade_hint}}</div>
                                </div>
                            </div>

                            <!-- Converter para MP4 -->
                            <div class="card" onclick="selectOption(8)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8M16 6l-4-4-4 4M12 2v13"/></svg>
                                </div>
                                <div class="title">{{converter_para_mp4}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{converter_para_mp4_hint}}</div>
                                </div>
                            </div>

                            <!-- DoVi to HDR10+ -->
                            <div class="card" onclick="selectOption(9)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="5"></circle><line x1="12" y1="1" x2="12" y2="3"></line><line x1="12" y1="21" x2="12" y2="23"></line><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line><line x1="1" y1="12" x2="3" y2="12"></line><line x1="21" y1="12" x2="23" y2="12"></line><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line></svg>
                                </div>
                                <div class="title">{{dovi_to_hdr10plus}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{dovi_to_hdr10plus_hint}}</div>
                                </div>
                            </div>

                            <!-- DoVi to HDR10+ Dynamic -->
                            <div class="card" onclick="selectOption(10)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M2 10s3-3 3-3 3 3 3 3 3-3 3-3 3 3 3 3M2 17s3-3 3-3 3 3 3 3 3-3 3-3 3 3 3 3"/></svg>
                                </div>
                                <div class="title">{{dovi_to_hdr10plus_dynamic}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{dovi_to_hdr10plus_dynamic_hint}}</div>
                                </div>
                            </div>

                            <!-- Remove DoVi Keep HDR10+ -->
                            <div class="card" onclick="selectOption(11)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M18 6L6 18M6 6l12 12"/></svg>
                                </div>
                                <div class="title">{{remove_dovi_keep_hdr10plus}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{remove_dovi_keep_hdr10plus_hint}}</div>
                                </div>
                            </div>

                            <!-- Baixar M3U8 -->
                            <div class="card" onclick="selectOption(12)">
                                <div class="icon">
                                    <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path><polyline points="7 10 12 15 17 10"></polyline><line x1="12" y1="15" x2="12" y2="3"></line></svg>
                                </div>
                                <div class="title">{{baixar_m3u8}}</div>
                                <div class="hint-overlay">
                                    <div class="hint-content">{{baixar_m3u8_hint}}</div>
                                </div>
                            </div>
                        </div>

                        <div class="footer">
                            <button class="cancel-btn" onclick="selectOption(-1)">{{cancelar}}</button>
                        </div>
                    </div>

                    <!-- Processing View -->
                    <div id="processing-view" class="state-container">
                        <h2 class="state-title">Aguardando Entrada...</h2>
                        <p style="color: #666; font-size: 15px;">Por favor, selecione os arquivos ou preencha as informações necessárias no aplicativo.</p>
                    </div>

                    <!-- Progress View -->
                    <div id="progress-view" class="state-container">
                        <h2 class="state-title">Executando Operação...</h2>
                        <div class="progress-bar-bg">
                            <div id="progress-bar" class="progress-bar-fill"></div>
                        </div>
                        <div class="progress-labels">
                            <span id="progress-percent">0.00%</span>
                            <span id="progress-time">Tempo restante: calculando...</span>
                        </div>
                        <button class="cancel-btn" onclick="cancelProgress()">Cancelar Operação</button>
                    </div>

                    <!-- Completed View -->
                    <div id="completed-view" class="state-container">
                        <h2 class="state-title" id="completed-title">Operação Concluída!</h2>
                        <div style="display: flex; gap: 15px; margin-top: 15px;">
                            <button id="open-folder-btn" class="log-btn" style="padding: 12px 24px; font-size: 14px;" onclick="openFolder()">
                                <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z"></path></svg>
                                Abrir Local do Arquivo
                            </button>
                            <button class="cancel-btn" style="padding: 12px 24px; font-size: 14px;" onclick="dismissCompletion()">
                                Voltar ao Menu Principal
                            </button>
                        </div>
                    </div>
                </div>

                <!-- Log Drawer -->
                <div class="drawer" id="drawer">
                    <div class="drawer-header">
                        <h3>Logs do Sistema</h3>
                        <button class="close-drawer" onclick="toggleLogs()">&times;</button>
                    </div>
                    <div class="terminal" id="terminal">
                        Iniciando leitura de logs...
                    </div>
                </div>

                <script>
                    const API_TOKEN = '{{api_token}}';
                    function apiFetch(url, options = {}) {
                        const headers = Object.assign({}, options.headers || {}, {
                            'X-CorteVideo-Token': API_TOKEN
                        });
                        return fetch(url, Object.assign({}, options, { headers: headers }));
                    }

                    let currentUIState = 'DASHBOARD';

                    function setUIState(state) {
                        currentUIState = state;
                        document.getElementById('dashboard-view').style.display = state === 'DASHBOARD' ? 'block' : 'none';
                        document.getElementById('processing-view').style.display = state === 'PROCESSING' ? 'flex' : 'none';
                        document.getElementById('progress-view').style.display = state === 'PROGRESS' ? 'flex' : 'none';
                        document.getElementById('completed-view').style.display = state === 'COMPLETED' ? 'flex' : 'none';
                    }

                    function selectOption(id) {
                        if (currentUIState !== 'DASHBOARD') return;
                        if (id !== -1) {
                            setUIState('PROCESSING');
                        }
                        apiFetch('/api/select-option?id=' + encodeURIComponent(id), { method: 'POST' })
                            .then(() => {
                                if (id === -1) {
                                    document.body.innerHTML = '<div style="display:flex;justify-content:center;align-items:center;height:100vh;flex-direction:column;background:#000;">' +
                                        '<h2 style="font-weight:800;letter-spacing:-0.5px;color:#fff;">Sessão Encerrada</h2>' +
                                        '<p style="color:#666;">Você já pode fechar esta aba.</p>' +
                                        '</div>';
                                }
                            });
                    }

                    function cancelProgress() {
                        apiFetch('/api/cancel-progress', { method: 'POST' })
                            .then(() => {
                                setUIState('DASHBOARD');
                            });
                    }

                    function openFolder() {
                        apiFetch('/api/open-folder', { method: 'POST' });
                    }

                    function dismissCompletion() {
                        apiFetch('/api/dismiss-completion', { method: 'POST' })
                            .then(() => {
                                setUIState('DASHBOARD');
                            });
                    }

                    const drawer = document.getElementById('drawer');
                    function toggleLogs() {
                        drawer.classList.toggle('open');
                        if (drawer.classList.contains('open')) {
                            updateLogs();
                        }
                    }

                    function updateLogs() {
                        if (!drawer.classList.contains('open')) return;

                        apiFetch('/api/logs')
                            .then(res => res.text())
                            .then(text => {
                                const terminal = document.getElementById('terminal');
                                const lines = text.split('\n');
                                let formattedHtml = '';

                                lines.forEach(line => {
                                    if (!line.trim()) return;
                                    let className = 'log-line';
                                    if (line.includes('INFO')) {
                                        className += ' log-info';
                                    } else if (line.includes('WARN')) {
                                        className += ' log-warn';
                                    } else if (line.includes('ERROR') || line.includes('Exception') || line.includes('FAILED')) {
                                        className += ' log-error';
                                    }
                                    formattedHtml += '<div class="' + className + '">' + escapeHtml(line) + '</div>';
                                });

                                terminal.innerHTML = formattedHtml;
                                terminal.scrollTop = terminal.scrollHeight;
                            });
                    }

                    function checkProgress() {
                        apiFetch('/api/progress')
                            .then(res => res.json())
                            .then(data => {
                                if (data.completed) {
                                    if (currentUIState !== 'COMPLETED') {
                                        setUIState('COMPLETED');
                                        document.getElementById('completed-title').innerText = data.completionMessage;
                                        document.getElementById('open-folder-btn').style.display = data.hasGeneratedFile ? 'flex' : 'none';
                                    }
                                } else if (data.active) {
                                    if (currentUIState !== 'PROGRESS') {
                                        setUIState('PROGRESS');
                                    }
                                    document.getElementById('progress-bar').style.width = data.progress + '%';
                                    document.getElementById('progress-percent').innerText = data.progress.toFixed(2) + '%';
                                    if (data.estimatedTimeRemaining > 0) {
                                        document.getElementById('progress-time').innerText = 'Tempo restante: ' + data.estimatedTimeRemaining.toFixed(1) + 's';
                                    } else {
                                        document.getElementById('progress-time').innerText = 'Tempo restante: calculando...';
                                    }
                                } else if (data.gatheringInputs) {
                                    if (currentUIState !== 'PROCESSING') {
                                        setUIState('PROCESSING');
                                    }
                                } else {
                                    if (currentUIState === 'PROGRESS' || currentUIState === 'PROCESSING' || currentUIState === 'COMPLETED') {
                                        setUIState('DASHBOARD');
                                    }
                                }
                            });
                    }

                    function escapeHtml(unsafe) {
                        return unsafe
                             .replace(/&/g, "&amp;")
                             .replace(/</g, "&lt;")
                             .replace(/>/g, "&gt;")
                             .replace(/"/g, "&quot;")
                             .replace(/'/g, "&#039;");
                    }

                    setInterval(updateLogs, 1500);
                    setInterval(checkProgress, 800);

                    let shutdownNotified = false;
                    function notifyShutdown() {
                        if (shutdownNotified) return;
                        shutdownNotified = true;
                        apiFetch('/api/shutdown', { method: 'POST', keepalive: true }).catch(() => {});
                    }

                    window.addEventListener('pagehide', () => {
                        notifyShutdown();
                    });
                    window.addEventListener('beforeunload', () => {
                        notifyShutdown();
                    });
                </script>
            </body>
            </html>
        """.trimIndent()
    }
}
