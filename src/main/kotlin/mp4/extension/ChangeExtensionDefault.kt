package mp4.extension

import java.io.File
import java.util.logging.Logger

class ChangeExtensionDefault : ChangeExtension {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun changeExtension(file: File): Boolean {
        val newFile = File(file.parentFile, "${file.nameWithoutExtension}.mp4")
        logger.info("Attempting to rename '${file.path}' to '${newFile.path}'")
        return try {
            val success = file.renameTo(newFile)
            if (success) {
                logger.info("Successfully renamed file.")
            } else {
                logger.warning("Failed to rename file. 'renameTo' returned false.")
            }
            success
        } catch (e: Exception) {
            logger.severe("Exception occurred during file rename: ${e.message}")
            false
        }
    }
}
