package data.fileUtilities

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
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

    /**
     * Returns a non-existing sibling path without changing the requested parent directory.
     *
     * This is used by pipelines whose output is not created through [FileUtilitiesDefault].
     * Keeping the original directory avoids silently redirecting media output while still
     * preventing an existing user file from being overwritten during normal execution.
     */
    fun uniqueSiblingFile(desiredFile: File): File {
        val absoluteDesired = desiredFile.absoluteFile
        val parent = absoluteDesired.parentFile
            ?: throw IllegalArgumentException("Output file must have a parent directory.")
        val extension = absoluteDesired.extension
        val baseName = absoluteDesired.nameWithoutExtension
        var candidate = absoluteDesired
        var counter = 1L

        while (candidate.exists()) {
            val suffix = if (extension.isBlank()) "" else ".${extension}"
            candidate = File(parent, "${baseName}_$counter$suffix")
            counter++
        }
        return candidate
    }

    /**
     * Publishes a completed temporary output without replacing an existing user file.
     *
     * A collision that happens after the initial name check is handled by selecting the next
     * sibling name and retrying the move.
     */
    fun moveAtomicallyWithoutOverwrite(sourceFile: File, desiredFile: File): File {
        var destination = uniqueSiblingFile(desiredFile)
        while (true) {
            try {
                try {
                    Files.move(
                        sourceFile.toPath(),
                        destination.toPath(),
                        StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (_: AtomicMoveNotSupportedException) {
                    Files.move(sourceFile.toPath(), destination.toPath())
                }
                return destination
            } catch (_: FileAlreadyExistsException) {
                destination = uniqueSiblingFile(destination)
            }
        }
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
