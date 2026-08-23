package data.fileUtilities

import org.slf4j.LoggerFactory
import java.io.File

/**
 * Default implementation of [VideoFormatChecker] providing a comprehensive set of
 * recognized video container and format extensions.
 *
 * @property supportedExtensions The set of recognized lowercase video file extensions.
 */
class DefaultVideoFormatChecker(
    private val supportedExtensions: Set<String> = DEFAULT_EXTENSIONS,
) : VideoFormatChecker {

    companion object {
        private val logger = LoggerFactory.getLogger(DefaultVideoFormatChecker::class.java)

        val DEFAULT_EXTENSIONS: Set<String> = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "flv", "wmv", "m4v",
            "ts", "m2ts", "mts", "vob", "ogv", "3gp", "f4v", "divx",
            "rmvb", "asf", "mpg", "mpeg", "m2v"
        )
    }

    override fun isSupportedVideoFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() == 0L) {
            return false
        }
        val ext = file.extension.lowercase()
        val isSupported = ext in supportedExtensions
        if (!isSupported) {
            logger.trace("File '{}' with extension '{}' is not recognized as a supported video format.", file.name, ext)
        }
        return isSupported
    }

    override fun getSupportedExtensions(): Set<String> = supportedExtensions
}
