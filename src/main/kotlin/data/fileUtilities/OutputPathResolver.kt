package data.fileUtilities

import java.io.File
import java.nio.file.Paths
import org.slf4j.LoggerFactory

/**
 * A utility object responsible for determining a valid, writable directory for output files.
 *
 * It attempts to use the user's preferred directory first, falling back to the current
 * working directory, and finally the user's "Videos" folder if the others are not writable.
 * It also provides methods to estimate usable disk space.
 */
object OutputPathResolver {
    private val logger = LoggerFactory.getLogger(OutputPathResolver::class.java)

    /**
     * Resolves a directory that is guaranteed to be writable, falling back to defaults if necessary.
     *
     * @param preferredDirectory The directory preferred by the user, can be null.
     * @return A [File] pointing to a writable directory.
     * @throws IllegalStateException If no writable directory could be resolved or created.
     */
    fun resolveWritableDirectory(preferredDirectory: File?): File {
        val candidates =
            listOfNotNull(
                preferredDirectory,
                File(System.getProperty("user.dir")),
                File(Paths.get(System.getProperty("user.home"), "Videos").toString())
            )

        return candidates.firstOrNull { candidate ->
            ensureDirectory(candidate) && candidate.canWrite()
        } ?: throw IllegalStateException("Could not resolve a writable output directory.")
    }

    /**
     * Returns the usable space (in bytes) of the directory containing the given file.
     *
     * @param file The file whose parent directory space is checked.
     * @return The usable space in bytes.
     */
    fun usableSpaceFor(file: File): Long {
        val directory = resolveWritableDirectory(file.parentFile ?: file)
        return directory.usableSpace
    }

    /**
     * Finds the minimum usable space among the directories containing the provided files.
     *
     * @param files A collection of files to check.
     * @return The minimum usable space found, in bytes.
     */
    fun minimumUsableSpace(files: Collection<File>): Long {
        if (files.isEmpty()) {
            return resolveWritableDirectory(File(System.getProperty("user.dir"))).usableSpace
        }

        return files.minOf { usableSpaceFor(it) }
    }

    private fun ensureDirectory(directory: File): Boolean {
        if (directory.exists()) {
            return directory.isDirectory
        }

        val created = directory.mkdirs()
        if (!created) {
            logger.warn("Failed to create directory {}", directory.absolutePath)
        }
        return created
    }
}
