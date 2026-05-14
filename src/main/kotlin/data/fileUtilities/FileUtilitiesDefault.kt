package data.fileUtilities

import java.awt.Desktop
import java.io.File
import org.slf4j.LoggerFactory

class FileUtilitiesDefault : FileUtilities {
    companion object {
        private val logger = LoggerFactory.getLogger(FileUtilitiesDefault::class.java)
    }

    override fun generateUniqueFileName(file: File): File {
        val writableDirectory = OutputPathResolver.resolveWritableDirectory(file.parentFile)
        var finalOutputFile = File(writableDirectory, file.name)

        logger.info("Resolved writable output directory: {}", writableDirectory.absolutePath)

        var baseName = finalOutputFile.nameWithoutExtension
        var counter = 1L

        val regex = "(.*)_([0-9]+)$".toRegex()
        val matchResult = regex.matchEntire(baseName)
        if (matchResult != null) {
            try {
                val existingCounter = matchResult.groupValues[2].toLong()
                baseName = matchResult.groupValues[1]
                counter = existingCounter + 1
            } catch (e: NumberFormatException) {
                logger.warn(
                    "Number in filename too large to be a counter: ${matchResult.groupValues[2]}\n${e.message}"
                )
            }
        }

        val extension = finalOutputFile.extension

        while (finalOutputFile.exists()) {
            logger.info("finalOutputFile exists!")

            val name = "${baseName}_$counter"
            finalOutputFile = File(finalOutputFile.parentFile, "$name.$extension")

            logger.info("new finalOutputFile: $finalOutputFile")
            counter++
        }

        logger.info("Generated unique file $finalOutputFile")
        return finalOutputFile
    }

    override fun clearDirectory(directory: File) {
        directory.listFiles()?.forEach {
            it.delete()
            logger.info("Deleted ${it.name}")
        }
    }

    override fun openOnExit(file: File) {
        if (!Desktop.isDesktopSupported() || !file.exists()) {
            logger.info("Skipping openOnExit for {}", file.absolutePath)
            return
        }

        Runtime.getRuntime()
            .addShutdownHook(
                Thread {
                    try {
                        logger.info("{} will be opened on exit", file)
                        Desktop.getDesktop().open(file)
                    } catch (t: Throwable) {
                        logger.warn("Failed to open {} on exit: {}", file.absolutePath, t.message)
                    }
                }
            )
    }

    override fun areItEmpty(file: File): Boolean {
        return if (file.walk().count { it.length() != 0L } == 0) {
            logger.warn("-- The file ${file.name} is empty! It will be ignored! --")
            true
        } else {
            false
        }
    }

    override fun prepareOutputDirectory(inputFile: File): File {
        val outputDir = File(inputFile.parent, inputFile.nameWithoutExtension)
        logger.info("Segments will be placed in directory: ${outputDir.absolutePath}")

        if (!outputDir.exists()) {
            if (!outputDir.mkdir()) {
                val errorMessage = "Failed to create output directory: ${outputDir.absolutePath}"
                logger.error(errorMessage)
                throw IllegalStateException(errorMessage)
            }
            logger.info("Output directory created successfully.")
        }

        openOnExit(outputDir)
        return outputDir
    }
}
