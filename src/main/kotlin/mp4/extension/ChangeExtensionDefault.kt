package mp4.extension

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.slf4j.LoggerFactory

/**
 * Default implementation of the [ChangeExtension] interface.
 *
 * This class safely renames a file to have an `.mp4` extension using [Files.move],
 * preventing silent file overwrites on POSIX systems when the destination already exists.
 */
class ChangeExtensionDefault : ChangeExtension {
    companion object {
        private val logger = LoggerFactory.getLogger(ChangeExtensionDefault::class.java)
    }

    /**
     * Renames the file to have an `.mp4` extension without overwriting existing files.
     *
     * @param file The file to rename.
     * @return `true` if the file was successfully renamed to have the `.mp4` extension, `false` otherwise.
     */
    override fun changeExtension(file: File): Boolean {
        if (!file.exists() || !file.isFile) {
            logger.warn("Cannot rename non-existing or non-regular file: {}", file.path)
            return false
        }

        val parent = file.parentFile ?: File(".")
        val newFile = File(parent, "${file.nameWithoutExtension}.mp4")

        if (file.absoluteFile == newFile.absoluteFile) {
            logger.info("File '{}' is already named with .mp4 extension.", file.path)
            return true
        }

        if (newFile.exists()) {
            logger.warn("Target file '{}' already exists. Aborting rename to prevent data overwrite.", newFile.path)
            return false
        }

        logger.info("Attempting to rename '${file.path}' to '${newFile.path}'")
        return try {
            try {
                Files.move(file.toPath(), newFile.toPath(), StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(file.toPath(), newFile.toPath())
            }
            logger.info("Successfully renamed file to '{}'.", newFile.path)
            true
        } catch (e: FileAlreadyExistsException) {
            logger.warn("Target file '{}' already exists (race condition detected). Aborting.\n${e.message}", newFile.path)
            false
        } catch (e: Exception) {
            logger.error("Exception occurred during file rename from '{}' to '{}': {}", file.path, newFile.path, e.message, e)
            false
        }
    }
}
