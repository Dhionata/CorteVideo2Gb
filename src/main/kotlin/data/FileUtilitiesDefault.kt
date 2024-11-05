package data

import interfaces.FileUtilities
import java.awt.Desktop
import java.io.File
import java.lang.Runtime
import java.lang.System
import java.nio.file.Paths
import java.util.logging.Logger

class FileUtilitiesDefault : FileUtilities {
    private val logger = Logger.getLogger(this::class.java.name)

    override fun generateUniqueFileName(file: File): File {
        var finalOutputFile = file
        var counter = 1

        if (!finalOutputFile.parentFile.canWrite()) {
            finalOutputFile = File(Paths.get(System.getProperty("user.home"), "Videos").toString())
            logger.info(
                "Path to original file cannot be written, set it to ${finalOutputFile.parent}"
            )
        }

        while (finalOutputFile.exists()) {
            val name = "${finalOutputFile.nameWithoutExtension}_$counter"
            finalOutputFile = File(finalOutputFile.parentFile, "$name.${finalOutputFile.extension}")
            counter++
        }

        logger.info("Generated unique file $finalOutputFile")
        return finalOutputFile
    }

    override fun clearDirectory(dir: File) {
        dir.listFiles()?.forEach {
            it.delete()
            logger.info("Deleted ${it.name}")
        }
    }

    override fun openOnExit(file: File) {
        if (file.isDirectory) {
            Runtime.getRuntime().addShutdownHook(Thread {
                Desktop.getDesktop().open(file)
            })
            logger.info("opened $file")
        }
    }

    override fun areItEmpty(file: File): Boolean {
        return if (file.length() == 0L) {
            logger.warning("-- O arquivo ${file.name} é vazio! Será ignorado! --")
            true
        } else {
            false
        }
    }
}
