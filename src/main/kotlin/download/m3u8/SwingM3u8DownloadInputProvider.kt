package download.m3u8

import data.fileUtilities.OutputPathResolver
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.fileSelector.DirectorySelector
import ui.userNotifier.UserNotifier
import java.awt.*
import java.io.File
import java.nio.file.Paths
import java.text.MessageFormat
import java.util.*
import javax.swing.*

/**
 * Swing-based [M3u8DownloadInputProvider] reused by both Classic and Web UIs.
 */
class SwingM3u8DownloadInputProvider(
    private val userNotifier: UserNotifier,
    private val directorySelector: DirectorySelector,
    private val messages: ResourceBundle,
    private val urlValidator: M3u8UrlValidator = M3u8UrlValidator(),
) : M3u8DownloadInputProvider {
    companion object {
        private val logger = LoggerFactory.getLogger(SwingM3u8DownloadInputProvider::class.java)
        private var lastOutputDirectory: File? = null
    }

    override fun collectDownloadRequest(): M3u8DownloadRequest {
        var urlsText = ""
        var selectedFormat = M3u8OutputFormat.MP4
        var selectedDirectory = resolveInitialDirectory()
        var customFileName = ""
        var referer = ""
        var userAgent = ""

        while (true) {
            val urlsArea = JTextArea(urlsText, 5, 50).apply {
                lineWrap = false
            }
            val urlsScrollPane = JScrollPane(urlsArea).apply {
                preferredSize = Dimension(520, 110)
            }

            val formatCombo = JComboBox(M3u8OutputFormat.entries.toTypedArray()).apply {
                selectedItem = selectedFormat
            }

            val directoryField = JTextField(selectedDirectory.absolutePath, 36).apply {
                isEditable = false
            }
            val browseButton = JButton(messages.getString("m3u8_escolher_pasta")).apply {
                addActionListener {
                    try {
                        val dirs = directorySelector.selectDirectories()
                        dirs.firstOrNull()?.let { chosen ->
                            selectedDirectory = chosen
                            directoryField.text = chosen.absolutePath
                        }
                    } catch (_: OperationCancelledException) {
                        logger.info("User cancelled destination directory chooser; keeping '{}'.", selectedDirectory.absolutePath)
                    }
                }
            }
            val directoryRow = JPanel(BorderLayout(6, 0)).apply {
                add(directoryField, BorderLayout.CENTER)
                add(browseButton, BorderLayout.EAST)
            }

            val fileNameField = JTextField(customFileName, 40)
            val refererField = JTextField(referer, 40)
            val userAgentField = JTextField(userAgent, 40)

            val panel = JPanel(GridBagLayout())
            val gbc = GridBagConstraints().apply {
                insets = Insets(4, 4, 4, 4)
                fill = GridBagConstraints.HORIZONTAL
                anchor = GridBagConstraints.WEST
                weightx = 1.0
                gridx = 0
            }

            var row = 0
            gbc.gridy = row++
            panel.add(JLabel(messages.getString("m3u8_urls_label")), gbc)

            gbc.gridy = row++
            gbc.fill = GridBagConstraints.BOTH
            gbc.weighty = 1.0
            panel.add(urlsScrollPane, gbc)

            gbc.fill = GridBagConstraints.HORIZONTAL
            gbc.weighty = 0.0
            gbc.gridy = row++
            panel.add(JLabel(messages.getString("m3u8_formato_label")), gbc)

            gbc.gridy = row++
            panel.add(formatCombo, gbc)

            gbc.gridy = row++
            panel.add(JLabel(messages.getString("m3u8_pasta_destino_label")), gbc)

            gbc.gridy = row++
            panel.add(directoryRow, gbc)

            gbc.gridy = row++
            panel.add(JLabel(messages.getString("m3u8_nome_arquivo_label")), gbc)

            gbc.gridy = row++
            panel.add(fileNameField, gbc)

            gbc.gridy = row++
            panel.add(JLabel(messages.getString("m3u8_referer_label")), gbc)

            gbc.gridy = row++
            panel.add(refererField, gbc)

            gbc.gridy = row++
            panel.add(JLabel(messages.getString("m3u8_user_agent_label")), gbc)

            gbc.gridy = row
            panel.add(userAgentField, gbc)

            val options = arrayOf(messages.getString("confirmar"), messages.getString("cancelar"))
            val result = JOptionPane.showOptionDialog(
                null,
                panel,
                messages.getString("m3u8_titulo_dialogo"),
                JOptionPane.DEFAULT_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[0]
            )

            if (result != JOptionPane.OK_OPTION) {
                logger.info("User cancelled M3U8 download dialog.")
                throw OperationCancelledException("M3U8 download cancelled.")
            }

            urlsText = urlsArea.text
            selectedFormat = (formatCombo.selectedItem as? M3u8OutputFormat) ?: M3u8OutputFormat.MP4
            customFileName = fileNameField.text.trim()
            referer = refererField.text.trim()
            userAgent = userAgentField.text.trim()

            val parsedUrls = urlValidator.parseUrls(urlsText)
            if (parsedUrls.isEmpty()) {
                userNotifier.showError(messages.getString("m3u8_url_vazia"))
                continue
            }

            val invalidUrl = parsedUrls.firstOrNull { candidate ->
                runCatching { urlValidator.validateUrl(candidate) }.isFailure
            }
            if (invalidUrl != null) {
                userNotifier.showError(MessageFormat.format(messages.getString("m3u8_url_invalida"), invalidUrl))
                continue
            }

            val validatedReferer = try {
                urlValidator.validateOptionalHeader(referer)
            } catch (_: IllegalArgumentException) {
                userNotifier.showError(messages.getString("m3u8_header_invalido"))
                continue
            }

            val validatedUserAgent = try {
                urlValidator.validateOptionalHeader(userAgent)
            } catch (_: IllegalArgumentException) {
                userNotifier.showError(messages.getString("m3u8_header_invalido"))
                continue
            }

            if (!selectedDirectory.exists() || !selectedDirectory.isDirectory) {
                userNotifier.showError(messages.getString("m3u8_pasta_invalida"))
                continue
            }

            lastOutputDirectory = selectedDirectory
            return M3u8DownloadRequest(
                urls = parsedUrls.map(urlValidator::validateUrl),
                outputDirectory = selectedDirectory,
                outputFormat = selectedFormat,
                customFileName = customFileName.ifBlank { null },
                referer = validatedReferer,
                userAgent = validatedUserAgent,
            )
        }
    }

    private fun resolveInitialDirectory(): File {
        val existingLast = lastOutputDirectory?.takeIf { it.exists() && it.isDirectory }
        if (existingLast != null) return existingLast

        val downloadsDir = File(Paths.get(System.getProperty("user.home"), "Downloads").toString())
        return OutputPathResolver.resolveWritableDirectory(downloadsDir)
    }
}
