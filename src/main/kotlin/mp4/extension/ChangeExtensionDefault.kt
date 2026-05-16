package mp4.extension

import java.io.File
import org.slf4j.LoggerFactory

/**
 * Default implementation of the [ChangeExtension] interface.
 *
 * This class uses the standard Java [File.renameTo] API to change the extension
 * of a file to `.mp4` directly on the file system.
 */
class ChangeExtensionDefault : ChangeExtension {
    companion object {
        private val logger = LoggerFactory.getLogger(ChangeExtensionDefault::class.java)
    }

    /**
     * Renames the file to have an `.mp4` extension.
     *
     * @param file The file to rename.
     * @return `true` if the rename operation was successful, `false` otherwise.
     */
    override fun changeExtension(file: File): Boolean {
        val newFile = File(file.parentFile, "${file.nameWithoutExtension}.mp4")
        logger.info("Attempting to rename '${file.path}' to '${newFile.path}'")
        return try {
            val success = file.renameTo(newFile)
            if (success) {
                logger.info("Successfully renamed file.")
            } else {
                logger.warn("Failed to rename file. 'renameTo' returned false.")
            }
            success
        } catch (e: Exception) {
            logger.error("Exception occurred during file rename: ${e.message}", e)
            false
        }
    }
}
