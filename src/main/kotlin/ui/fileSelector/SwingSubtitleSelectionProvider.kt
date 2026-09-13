package ui.fileSelector

import org.slf4j.LoggerFactory
import java.io.File
import java.util.*
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * Swing-based [SubtitleSelectionProvider] that presents a [JFileChooser] configured
 * specifically for selecting subtitle files (.srt, .ass).
 *
 * @property messages Resource bundle for localized dialog title text and file filter description.
 */
class SwingSubtitleSelectionProvider(
    private val messages: ResourceBundle,
) : SubtitleSelectionProvider {

    companion object {
        private val logger = LoggerFactory.getLogger(SwingSubtitleSelectionProvider::class.java)
    }

    override fun selectSubtitlePath(lastDirectory: File?): File? {
        val title = if (messages.containsKey("dialogTitleSubtitle")) {
            messages.getString("dialogTitleSubtitle")
        } else {
            "Selecione o arquivo de legenda"
        }

        val fileChooser = JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = JFileChooser.FILES_ONLY
            isMultiSelectionEnabled = false
            lastDirectory?.let {
                if (it.exists()) {
                    currentDirectory = if (it.isDirectory) it else it.parentFile
                }
            }
            val filterDescription = if (messages.containsKey("filtro_legendas")) {
                messages.getString("filtro_legendas")
            } else {
                "Legendas (*.srt, *.ass)"
            }
            val filter = FileNameExtensionFilter(filterDescription, "srt", "ass")
            addChoosableFileFilter(filter)
            fileFilter = filter
        }

        val result = fileChooser.showOpenDialog(null)
        if (result == JFileChooser.APPROVE_OPTION) {
            val selected = fileChooser.selectedFile
            if (selected != null) {
                logger.info("Subtitle file selected: ${selected.name}")
                return selected
            }
        }

        logger.info("User cancelled subtitle selection dialog.")
        return null
    }
}
