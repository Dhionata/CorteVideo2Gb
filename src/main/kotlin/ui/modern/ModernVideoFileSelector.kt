package ui.modern

import data.fileUtilities.FileUtilities
import java.io.File
import java.util.*
import javax.swing.JFileChooser
import kotlin.system.exitProcess
import org.slf4j.LoggerFactory
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier

class ModernVideoFileSelector(
        private val userNotifier: UserNotifier,
        private val fileUtilities: FileUtilities,
        private val messages: ResourceBundle,
) : VideoFileSelector {
    private lateinit var lastDirectory: File
    private val logger = LoggerFactory.getLogger(ModernVideoFileSelector::class.java)

    private fun createFileChooser(many: Boolean): JFileChooser {
        return JFileChooser().apply {
            if (::lastDirectory.isInitialized) {
                currentDirectory = lastDirectory
            }
            fileSelectionMode = JFileChooser.FILES_ONLY
            isMultiSelectionEnabled = many
            dialogTitle = messages.getString("dialogTitle")
        }
    }

    override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
        logger.info("Opening modern file chooser. Multi-select: $many, Ignore size: $ignoreSize")
        val fileChooser = createFileChooser(many)
        val userSelection = fileChooser.showOpenDialog(null)

        if (userSelection == JFileChooser.APPROVE_OPTION) {
            logger.info("User approved file selection.")
            val selectedFiles =
                    fileChooser.selectedFiles.takeIf { it.isNotEmpty() }
                            ?: fileChooser.selectedFile?.let { arrayOf(it) } ?: emptyArray()

            if (selectedFiles.isEmpty()) {
                logger.error("JFileChooser returned APPROVE_OPTION but no files were selected.")
                throw RuntimeException("Can't define the file(s) in fileChooser!")
            }

            val filteredSelectedFiles = selectedFiles.filter { !fileUtilities.areItEmpty(it) }

            return if (filteredSelectedFiles.isNotEmpty()) {
                handleFileSelection(filteredSelectedFiles.toList(), ignoreSize)
            } else {
                logger.warn("All selected files were empty. Prompting user to select again.")
                userNotifier.showWarning(
                        "All selected files from ${selectedFiles.first().parentFile} are empty!\nPlease select other files."
                )
                selectVideoFiles(many, ignoreSize)
            }
        } else {
            logger.warn("User cancelled file selection. Exiting application.")
            exitProcess(0)
        }
    }

    private fun handleFileSelection(files: List<File>, ignoreSize: Boolean): List<File> {
        if (!ignoreSize && files.size == 1) {
            val file = files.first()
            if (file.length() <= 2_000_000_000 && file.extension.equals("mp4", ignoreCase = true)) {
                if (userNotifier.smallFile() == 0) {
                    return selectVideoFiles(false, ignoreSize)
                } else {
                    exitProcess(0)
                }
            }
        }
        lastDirectory = files.first().parentFile
        return files
    }
}
