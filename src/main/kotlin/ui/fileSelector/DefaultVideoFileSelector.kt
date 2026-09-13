package ui.fileSelector

import data.fileUtilities.DefaultDirectoryVideoScanner
import data.fileUtilities.DirectoryVideoScanner
import data.fileUtilities.FileUtilities
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.*

/**
 * Default implementation of [VideoFileSelector] that automatically determines whether
 * the user selected files or directories without requiring an initial mode choice.
 *
 * If directories are chosen, it recursively scans them for supported video files,
 * combines them with any directly selected files, validates that they are non-empty,
 * and passes them to downstream processing.
 *
 * @property userNotifier Service for interacting with the user (messages, warnings).
 * @property fileUtilities Service for file system utility operations.
 * @property messages Resource bundle for localized messages.
 * @property directoryVideoScanner Service for scanning directories recursively for videos.
 * @property rawSelectionProvider Provider responsible for prompting the raw file chooser dialog.
 * @property subtitleSelectionProvider Provider responsible for prompting the subtitle file chooser dialog.
 */
class DefaultVideoFileSelector(
    private val userNotifier: UserNotifier,
    private val fileUtilities: FileUtilities,
    private val messages: ResourceBundle,
    private val directoryVideoScanner: DirectoryVideoScanner = DefaultDirectoryVideoScanner(),
    private val rawSelectionProvider: RawSelectionProvider = SwingRawSelectionProvider(messages),
    private val subtitleSelectionProvider: SubtitleSelectionProvider = SwingSubtitleSelectionProvider(messages),
) : VideoFileSelector {

    companion object {
        private val logger: Logger = LoggerFactory.getLogger(DefaultVideoFileSelector::class.java)
    }

    private var lastDirectory: File? = null

    override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
        logger.info("Initiating unified video selection. Multi-select: $many, Ignore size: $ignoreSize")

        val rawSelections = rawSelectionProvider.selectRawPaths(many, lastDirectory)
        if (rawSelections.isEmpty()) {
            logger.info("No files or directories selected, cancelling operation.")
            throw OperationCancelledException("File/directory selection cancelled.")
        }

        val directFiles = mutableListOf<File>()
        val directories = mutableListOf<File>()

        for (item in rawSelections) {
            if (item.isDirectory) {
                directories.add(item)
            } else if (item.isFile) {
                directFiles.add(item)
            }
        }

        val scannedVideos = if (directories.isNotEmpty()) {
            logger.info("Scanning ${directories.size} selected director(ies) recursively for videos...")
            directoryVideoScanner.scanForVideoFiles(directories)
        } else {
            emptyList()
        }

        // Combine direct files and scanned directory files, preserving order and removing duplicates
        val combinedVideos = LinkedHashSet<File>().apply {
            addAll(directFiles)
            addAll(scannedVideos)
        }.toList()

        val filteredVideos = combinedVideos.filter { !fileUtilities.areItEmpty(it) }

        if (filteredVideos.isEmpty()) {
            logger.warn("No valid, non-empty video files found in selection.")
            val warningMsg = if (messages.containsKey("nenhum_video_encontrado")) {
                messages.getString("nenhum_video_encontrado")
            } else {
                "Nenhum arquivo de vídeo suportado foi encontrado!\nPor favor, selecione outros arquivos ou pastas."
            }
            userNotifier.showWarning(warningMsg)
            return selectVideoFiles(many, ignoreSize)
        }

        return validateAndFinalizeFiles(filteredVideos, many, ignoreSize)
    }

    override fun selectSubtitleFile(): File {
        logger.info("Initiating subtitle selection.")
        val file = subtitleSelectionProvider.selectSubtitlePath(lastDirectory)
            ?: run {
                logger.info("Subtitle selection cancelled by user.")
                throw OperationCancelledException("Subtitle selection cancelled.")
            }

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
            logger.warn("Selected subtitle file has unsupported extension: $ext")
            val warningMsg = if (messages.containsKey("nenhuma_legenda_encontrada")) {
                messages.getString("nenhuma_legenda_encontrada")
            } else {
                "Por favor, selecione um arquivo de legenda válido (.srt ou .ass)!"
            }
            userNotifier.showWarning(warningMsg)
            return selectSubtitleFile()
        }

        lastDirectory = file.parentFile
        logger.info("Subtitle file selected: ${file.name}")
        return file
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
