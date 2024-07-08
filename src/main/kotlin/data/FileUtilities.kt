package data

import java.io.File
import java.util.logging.Logger

class FileUtilities {
    private val logger = Logger.getLogger(this::class.java.name)

    fun generateUniqueFileName(file: File): File {
        var finalOutputFile = file
        var counter = 1

        while (finalOutputFile.exists()) {
            val name = "${file.nameWithoutExtension}_$counter"
            finalOutputFile = File(file.parentFile, "$name.mp4")
            counter++
        }

        logger.info("Generated unique file $finalOutputFile")
        return finalOutputFile
    }

    fun clearDirectory(dir: File) {
        dir.listFiles()?.forEach {
            it.delete()
            logger.info("Deleted ${it.name}")
        }
    }
}
