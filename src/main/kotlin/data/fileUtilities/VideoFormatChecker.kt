package data.fileUtilities

import java.io.File

/**
 * Defines a contract for checking whether a given file is a supported video file.
 */
interface VideoFormatChecker {

    /**
     * Determines whether the specified [file] is a supported, non-empty video file.
     *
     * @param file The file to evaluate.
     * @return `true` if the file has a supported video extension, exists, is a regular file,
     *         and is not empty; `false` otherwise.
     */
    fun isSupportedVideoFile(file: File): Boolean

    /**
     * Returns the set of supported video file extensions (in lower-case, without leading dots).
     */
    fun getSupportedExtensions(): Set<String>
}
