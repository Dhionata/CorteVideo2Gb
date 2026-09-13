package ui.fileSelector

import data.fileUtilities.FileUtilities
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.userNotifier.UserNotifier
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.io.FilenameFilter
import java.util.*

/**
 * Implementation of [VideoFileSelector] that uses the native operating system's
 * file selector via AWT's [FileDialog].
 *
 * It manages the native file dialog, remembers the last used directory, and performs
 * initial validation on the selected files (e.g., checking if they are empty or prompting
 * if a file is unexpectedly small).
 *
 * @property userNotifier Service for interacting with the user (e.g., warnings).
 * @property fileUtilities Service for file system operations.
 * @property messages Resource bundle for localized text.
 */
class AwtFileDialogVideoFileSelector(
    private val userNotifier: UserNotifier,
    private val fileUtilities: FileUtilities,
    private val messages: ResourceBundle,
) : VideoFileSelector {
    companion object {
        private val logger: Logger = LoggerFactory.getLogger(AwtFileDialogVideoFileSelector::class.java)
    }

    private lateinit var lastDirectory: File

    override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
        logger.info("Opening native file dialog. Multi-select: $many, Ignore size: $ignoreSize")

        val dummyFrame = Frame().apply {
            isUndecorated = true
            setSize(1, 1)
            setLocationRelativeTo(null)
            isVisible = true
        }

        val selectedFiles = try {
            val fileDialog = FileDialog(dummyFrame, messages.getString("dialogTitle"), FileDialog.LOAD).apply {
                isMultipleMode = many
                if (::lastDirectory.isInitialized) {
                    directory = lastDirectory.absolutePath
                    logger.info("Setting native file dialog directory to last used: ${lastDirectory.absolutePath}")
                } else {
                    logger.info("No last directory saved, using default.")
                }
            }

            fileDialog.isVisible = true
            fileDialog.files ?: emptyArray()
        } finally {
            dummyFrame.dispose()
        }

        if (selectedFiles.isNotEmpty()) {
            logger.info("User approved native file selection.")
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
            logger.info("User cancelled native file selection.")
            throw OperationCancelledException("File selection cancelled.")
        }
    }

    override fun selectSubtitleFile(): File {
        logger.info("Opening native file dialog for subtitle selection.")

        val dummyFrame = Frame().apply {
            isUndecorated = true
            setSize(1, 1)
            setLocationRelativeTo(null)
            isVisible = true
        }

        val title = if (messages.containsKey("dialogTitleSubtitle")) {
            messages.getString("dialogTitleSubtitle")
        } else {
            "Selecione o arquivo de legenda"
        }

        val selectedFiles = try {
            val fileDialog = FileDialog(dummyFrame, title, FileDialog.LOAD).apply {
                isMultipleMode = false
                if (::lastDirectory.isInitialized) {
                    directory = lastDirectory.absolutePath
                    logger.info("Setting native file dialog directory to last used: ${lastDirectory.absolutePath}")
                }
                filenameFilter = FilenameFilter { _, name ->
                    val lower = name.lowercase()
                    lower.endsWith(".srt") || lower.endsWith(".ass")
                }
            }

            fileDialog.isVisible = true
            fileDialog.files ?: emptyArray()
        } finally {
            dummyFrame.dispose()
        }

        if (selectedFiles.isEmpty()) {
            logger.info("User cancelled native subtitle file selection.")
            throw OperationCancelledException("Subtitle selection cancelled.")
        }

        val file = selectedFiles.first()
        if (fileUtilities.areItEmpty(file)) {
            logger.warn("Selected subtitle file is empty: ${file.name}")
            val warningMsg = if (messages.containsKey("arquivo_legenda_vazio")) {
                messages.getString("arquivo_legenda_vazio")
            } else {
                "O arquivo de legenda selecionado está vazio!\nPor favor, selecione outro arquivo."
            }
            userNotifier.showWarning(warningMsg)
            return selectSubtitleFile()
        }

        val ext = file.extension.lowercase()
        if (ext !in listOf("srt", "ass")) {
            logger.warn("Selected subtitle file is not supported (.srt, .ass): ${file.name}")
            val warningMsg = if (messages.containsKey("nenhuma_legenda_encontrada")) {
                messages.getString("nenhuma_legenda_encontrada")
            } else {
                "Por favor, selecione um arquivo de legenda válido (.srt ou .ass)!"
            }
            userNotifier.showWarning(warningMsg)
            return selectSubtitleFile()
        }

        lastDirectory = file.parentFile
        logger.info("Final selected subtitle file: ${file.name}")
        return file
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
                    return selectVideoFiles(many)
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
