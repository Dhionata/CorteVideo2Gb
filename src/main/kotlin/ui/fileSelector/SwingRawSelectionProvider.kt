package ui.fileSelector

import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.io.File
import java.util.*
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

/**
 * Swing-based [RawSelectionProvider] that presents a unified [JFileChooser] allowing
 * users to select files, directories, or both simultaneously without a preliminary prompt.
 *
 * @property messages Resource bundle for localized dialog title text.
 */
class SwingRawSelectionProvider(
    private val messages: ResourceBundle,
) : RawSelectionProvider {

    companion object {
        private val logger = LoggerFactory.getLogger(SwingRawSelectionProvider::class.java)
    }

    override fun selectRawPaths(many: Boolean, lastDirectory: File?): List<File> {
        val title = if (messages.containsKey("dialogTitle")) {
            messages.getString("dialogTitle")
        } else {
            "Selecione arquivo(s) ou pasta(s)"
        }

        val fileChooser = JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = JFileChooser.FILES_AND_DIRECTORIES
            isMultiSelectionEnabled = many
            lastDirectory?.let {
                if (it.exists()) {
                    currentDirectory = if (it.isDirectory) it else it.parentFile
                }
            }
            val filter = FileNameExtensionFilter(
                "Vídeos (*.mp4, *.mkv, *.avi, *.mov, *.webm, *.ts...)",
                "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
                "ts", "m2ts", "mts", "vob", "ogv", "3gp", "f4v", "divx",
                "rmvb", "asf", "mpg", "mpeg", "m2v"
            )
            addChoosableFileFilter(filter)
            fileFilter = filter
        }

        val result = fileChooser.showOpenDialog(null)
        if (result == JFileChooser.APPROVE_OPTION) {
            val selected = if (many) {
                fileChooser.selectedFiles.toList()
            } else {
                listOfNotNull(fileChooser.selectedFile)
            }

            if (selected.isNotEmpty()) {
                logger.info("Raw selection approved: ${selected.size} path(s) chosen.")
                return selected
            }
        }

        logger.info("User cancelled file/directory selection dialog.")
        throw OperationCancelledException("File/directory selection cancelled.")
    }
}
