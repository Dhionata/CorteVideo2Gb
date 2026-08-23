package data.fileUtilities

import org.slf4j.LoggerFactory
import java.io.File

/**
 * Default implementation of [DirectoryVideoScanner] that traverses directory trees recursively
 * and gathers all supported video files using a [VideoFormatChecker].
 *
 * @property videoFormatChecker Service used to check whether a file is a valid supported video.
 */
class DefaultDirectoryVideoScanner(
    private val videoFormatChecker: VideoFormatChecker = DefaultVideoFormatChecker(),
) : DirectoryVideoScanner {

    companion object {
        private val logger = LoggerFactory.getLogger(DefaultDirectoryVideoScanner::class.java)
    }

    override fun scanForVideoFiles(sources: Collection<File>): List<File> {
        logger.info("Starting recursive video scan for ${sources.size} source item(s).")
        val discoveredFiles = mutableMapOf<String, File>()

        for (source in sources) {
            if (!source.exists()) {
                logger.warn("Source path does not exist: {}", source.absolutePath)
                continue
            }

            if (source.isFile) {
                if (videoFormatChecker.isSupportedVideoFile(source)) {
                    val key = resolveFileKey(source)
                    discoveredFiles.putIfAbsent(key, source)
                } else {
                    logger.debug("File is not a supported video: {}", source.name)
                }
            } else if (source.isDirectory) {
                logger.info("Scanning directory recursively: {}", source.absolutePath)
                try {
                    source.walkTopDown()
                        .onFail { file, exception ->
                            logger.warn("Failed to access '{}' during directory traversal: {}", file.absolutePath, exception.message)
                        }
                        .filter { it.isFile && videoFormatChecker.isSupportedVideoFile(it) }
                        .forEach { videoFile ->
                            val key = resolveFileKey(videoFile)
                            discoveredFiles.putIfAbsent(key, videoFile)
                        }
                } catch (e: Exception) {
                    logger.error("Error while traversing directory '{}': {}", source.absolutePath, e.message, e)
                }
            }
        }

        val result = discoveredFiles.values.sortedBy { it.absolutePath }
        logger.info("Recursive video scan finished. Discovered ${result.size} supported video file(s).")
        return result
    }

    private fun resolveFileKey(file: File): String {
        return try {
            file.canonicalPath
        } catch (_: Exception) {
            file.absolutePath
        }
    }
}
