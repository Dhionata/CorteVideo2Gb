package ui.fileSelector

import data.fileUtilities.FileUtilities
import java.io.File
import java.util.*
import javax.swing.JFileChooser
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.userNotifier.UserNotifier

/**
 * Implementation of [VideoFileSelector] that uses Swing's [JFileChooser] for file selection.
 *
 * It manages the file chooser dialog, remembers the last used directory, and performs
 * initial validation on the selected files (e.g., checking if they are empty or prompting
 * if a file is unexpectedly small).
 *
 * @property userNotifier Service for interacting with the user (e.g., warnings).
 * @property fileUtilities Service for file system operations.
 * @property messages Resource bundle for localized text.
 */
class JFileChooserVideoFileSelector(
    private val userNotifier: UserNotifier,
    private val fileUtilities: FileUtilities,
    private val messages: ResourceBundle,
) : VideoFileSelector {
    companion object {
        private val logger: org.slf4j.Logger = LoggerFactory.getLogger(JFileChooserVideoFileSelector::class.java)
    }

    private lateinit var lastDirectory: File

    override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
        logger.info("Opening file chooser. Multi-select: $many, Ignore size: $ignoreSize")
        val fileChooser = createFileChooser(many)
        val userSelection = fileChooser.showOpenDialog(null)

        if (userSelection == JFileChooser.APPROVE_OPTION) {
            logger.info("User approved file selection.")
            val selectedFiles = fileChooser.selectedFiles.takeIf { it.isNotEmpty() } ?: fileChooser.selectedFile?.let { arrayOf(it) } ?: emptyArray()

            if (selectedFiles.isEmpty()) {
                logger.error("JFileChooser returned APPROVE_OPTION but no files were selected.")
                throw RuntimeException("Can't define the file(s) in fileChooser!")
            }

            logger.info("Initially selected ${selectedFiles.size} file(s): ${selectedFiles.joinToString { it.name }}")
            val filteredSelectedFiles = selectedFiles.filter { !fileUtilities.areItEmpty(it) }

            return if (filteredSelectedFiles.isNotEmpty()) {
                logger.info("Found ${filteredSelectedFiles.size} non-empty file(s).")
                handleFileSelection(filteredSelectedFiles, many, ignoreSize)
            } else {
                logger.warn("All selected files were empty. Prompting user to select again.")
                userNotifier.showWarning(
                    "All selected files from ${selectedFiles.first().parentFile} are empty!\nPlease select other files."
                )
                selectVideoFiles(many, ignoreSize)
            }
        } else {
            logger.info("User cancelled file selection.")
            throw OperationCancelledException("File selection cancelled.")
        }
    }

    private fun createFileChooser(many: Boolean): JFileChooser {
        return JFileChooser().apply {
            if (::lastDirectory.isInitialized) {
                currentDirectory = lastDirectory
                logger.info("Setting file chooser directory to last used: ${lastDirectory.absolutePath}")
            } else {
                logger.info("No last directory saved, using default.")
            }
            fileSelectionMode = JFileChooser.FILES_ONLY
            isMultiSelectionEnabled = many
            dialogTitle = messages.getString("dialogTitle")
        }
    }

    private fun handleFileSelection(
        files: List<File>,
        many: Boolean,
        ignoreSize: Boolean,
    ): List<File> {
        logger.info("Handling file selection for: ${files.joinToString { it.name }}. Ignore size constraint: $ignoreSize")
        if (!ignoreSize && files.size == 1) {
            val file = files.first()
            logger.info("Performing size check for single file: ${file.name}, size: ${file.length()}, extension: ${file.extension}")
            if (file.length() <= 2_000_000_000 && file.extension.equals("mp4", ignoreCase = true)) {
                logger.warn("File is smaller than 2GB and is already an MP4. Prompting user.")
                if (userNotifier.smallFile() == 0) {
                    logger.info("User chose to select another file.")
                    return selectVideoFiles(many, ignoreSize)
                } else {
                    logger.info("User cancelled small file selection flow.")
                    throw OperationCancelledException("Small file selection cancelled.")
                }
            }
        }
        lastDirectory = files.first().parentFile
        logger.info("Updating last directory to: ${lastDirectory.absolutePath}")
        logger.info("Final selected files: ${files.joinToString { it.name }}")
        return files
    }
}
