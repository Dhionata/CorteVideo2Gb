package ui.fileSelector

import data.fileUtilities.DefaultDirectoryVideoScanner
import data.fileUtilities.DirectoryVideoScanner
import data.fileUtilities.FileUtilities
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.userNotifier.UserNotifier
import java.io.File
import java.text.MessageFormat
import java.util.*

/**
 * Default implementation of [VideoFileSelector] that allows the user to choose whether
 * they want to select individual video files or entire directories.
 *
 * When directories are chosen, it recursively scans all subdirectories to discover all
 * supported video files, validates them, and passes them to the downstream processing pipeline.
 *
 * @property userNotifier Service for interacting with the user (messages, prompts, warnings).
 * @property fileUtilities Service for file system utility operations.
 * @property messages Resource bundle for localized messages.
 * @property fileSelector Delegate for selecting individual files.
 * @property directorySelector Delegate for selecting directories.
 * @property directoryVideoScanner Service for scanning directories recursively for videos.
 * @property selectionSourcePrompt Dialog prompt to select between Files and Directories.
 */
class DefaultVideoFileSelector(
    private val userNotifier: UserNotifier,
    private val fileUtilities: FileUtilities,
    private val messages: ResourceBundle,
    private val fileSelector: VideoFileSelector = AwtFileDialogVideoFileSelector(userNotifier, fileUtilities, messages),
    private val directorySelector: DirectorySelector = JFileChooserDirectorySelector(messages),
    private val directoryVideoScanner: DirectoryVideoScanner = DefaultDirectoryVideoScanner(),
    private val selectionSourcePrompt: SelectionSourcePrompt = DefaultSelectionSourcePrompt(messages),
) : VideoFileSelector {

    companion object {
        private val logger: Logger = LoggerFactory.getLogger(DefaultVideoFileSelector::class.java)
    }

    private var lastDirectory: File? = null

    override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
        logger.info("Initiating video selection. Multi-select: $many, Ignore size: $ignoreSize")

        val selectionType = selectionSourcePrompt.promptSelectionSource()
        return when (selectionType) {
            SelectionSourceType.FILES -> {
                logger.info("Delegating to individual file selector.")
                fileSelector.selectVideoFiles(many, ignoreSize)
            }

            SelectionSourceType.DIRECTORIES -> {
                logger.info("Proceeding with directory selection and recursive scan.")
                handleDirectorySelection(many, ignoreSize)
            }
        }
    }

    private fun handleDirectorySelection(many: Boolean, ignoreSize: Boolean): List<File> {
        val selectedDirectories = directorySelector.selectDirectories(many)
        if (selectedDirectories.isEmpty()) {
            logger.info("No directories selected, cancelling operation.")
            throw OperationCancelledException("Directory selection cancelled.")
        }

        logger.info("Selected ${selectedDirectories.size} director(ies): ${selectedDirectories.joinToString { it.name }}")
        val discoveredVideos = directoryVideoScanner.scanForVideoFiles(selectedDirectories)

        if (discoveredVideos.isEmpty()) {
            logger.warn("No supported video files found in selected directories.")
            val warningMsg = if (messages.containsKey("nenhum_video_encontrado")) {
                messages.getString("nenhum_video_encontrado")
            } else {
                "Nenhum arquivo de vídeo suportado foi encontrado na(s) pasta(s) selecionada(s)!\nPor favor, selecione outras pastas ou arquivos."
            }
            userNotifier.showWarning(warningMsg)
            return selectVideoFiles(many, ignoreSize)
        }

        val filteredVideos = discoveredVideos.filter { !fileUtilities.areItEmpty(it) }
        if (filteredVideos.isEmpty()) {
            logger.warn("All discovered video files in the selected directories were empty.")
            userNotifier.showWarning("All video files found in the selected directories are empty!\nPlease select other folders or files.")
            return selectVideoFiles(many, ignoreSize)
        }

        if (messages.containsKey("videos_encontrados_pasta")) {
            val template = messages.getString("videos_encontrados_pasta")
            val infoMsg = MessageFormat.format(template, filteredVideos.size)
            logger.info("Found videos message: {}", infoMsg)
        }

        return validateAndFinalizeFiles(filteredVideos, many, ignoreSize)
    }

    private fun validateAndFinalizeFiles(
        files: List<File>,
        many: Boolean,
        ignoreSize: Boolean,
    ): List<File> {
        logger.info("Validating ${files.size} video file(s). Ignore size constraint: $ignoreSize")

        if (!ignoreSize && files.size == 1) {
            val file = files.first()
            logger.info("Performing size check for single file: ${file.name}, size: ${file.length()}, extension: ${file.extension}")
            if (file.length() <= 2_000_000_000 && file.extension.equals("mp4", ignoreCase = true)) {
                logger.warn("File is smaller than 2GB and is already an MP4. Prompting user.")
                if (userNotifier.smallFile() == 0) {
                    logger.info("User chose to select another file/folder.")
                    return selectVideoFiles(many, ignoreSize)
                } else {
                    logger.info("User cancelled small file selection flow.")
                    throw OperationCancelledException("Small file selection cancelled.")
                }
            }
        }

        lastDirectory = files.first().parentFile
        logger.info("Final selected video files count: ${files.size}")
        return files
    }
}
