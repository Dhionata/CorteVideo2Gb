package data

import java.io.File
import java.nio.file.Paths
import java.util.logging.Logger

class FileUtilities {
    private val logger = Logger.getLogger(this::class.java.name)

    fun generateUniqueFileName(file: File): File {
        var finalOutputFile = file
        var counter = 1

        if (finalOutputFile.canRead() || finalOutputFile.parentFile.canWrite()) {
            finalOutputFile = File(Paths.get(System.getProperty("user.home"), "Videos").toString())
            logger.info(
                "Caminho para o arquivo original não pode ser lido ou escrito, definido o caminho para " +
                        "${finalOutputFile.parent}"
            )
        }

        while (finalOutputFile.exists()) {
            val name = "${file.nameWithoutExtension}_$counter"
            finalOutputFile = File(finalOutputFile.parentFile, "$name.mp4")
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
