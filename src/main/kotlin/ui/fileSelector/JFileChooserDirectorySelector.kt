package ui.fileSelector

import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.io.File
import java.util.*
import javax.swing.JFileChooser

/**
 * Implementation of [DirectorySelector] that uses Swing's [JFileChooser] configured
 * for directory selection with multi-selection support and persistent last directory.
 *
 * @property messages Resource bundle for localized dialog title text.
 */
class JFileChooserDirectorySelector(
    private val messages: ResourceBundle,
) : DirectorySelector {

    companion object {
        private val logger = LoggerFactory.getLogger(JFileChooserDirectorySelector::class.java)
        private var lastDirectory: File? = null
    }

    override fun selectDirectories(many: Boolean): List<File> {
        logger.info("Opening directory chooser dialog. Multi-selection: $many")

        val title = if (messages.containsKey("dialogTitleFolder")) {
            messages.getString("dialogTitleFolder")
        } else {
            "Selecione a(s) pasta(s)"
        }

        val fileChooser = JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            isMultiSelectionEnabled = many
            lastDirectory?.let {
                if (it.exists()) {
                    currentDirectory = it
                }
            }
        }

        val result = fileChooser.showOpenDialog(null)
        if (result == JFileChooser.APPROVE_OPTION) {
            val selectedFiles = if (many) {
                fileChooser.selectedFiles.filter { it.isDirectory }
            } else {
                listOfNotNull(fileChooser.selectedFile?.takeIf { it.isDirectory })
            }

            if (selectedFiles.isEmpty() && fileChooser.selectedFile != null && fileChooser.selectedFile.isDirectory) {
                val fallbackList = listOf(fileChooser.selectedFile)
                updateLastDirectory(fallbackList.first())
                logger.info("Selected single directory fallback: ${fallbackList.first().absolutePath}")
                return fallbackList
            }

            if (selectedFiles.isNotEmpty()) {
                updateLastDirectory(selectedFiles.first())
                logger.info("Selected ${selectedFiles.size} director(ies): ${selectedFiles.joinToString { it.absolutePath }}")
                return selectedFiles
            }
        }

        logger.info("User cancelled directory selection.")
        throw OperationCancelledException("Directory selection cancelled.")
    }

    private fun updateLastDirectory(dir: File) {
        lastDirectory = if (dir.isDirectory) dir else dir.parentFile
    }
}
