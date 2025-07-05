package mp4.extension

import org.slf4j.LoggerFactory
import java.io.File

class ChangeExtensionDefault : ChangeExtension {
    companion object {
        private val logger = LoggerFactory.getLogger(ChangeExtensionDefault::class.java)
    }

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
