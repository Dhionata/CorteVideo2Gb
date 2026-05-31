package data.fileUtilities

import java.awt.Desktop
import java.io.File
import org.slf4j.LoggerFactory

/**
 * Default implementation of the [FileUtilities] interface.
 *
 * This class provides standard file system operations using the Java `File` API and `Desktop` API.
 * It handles resolving writable directories, generating unique filenames by appending incremental
 * counters, clearing directories, and opening files or directories automatically upon application exit.
 */
class FileUtilitiesDefault : FileUtilities {
    companion object {
        private val logger = LoggerFactory.getLogger(FileUtilitiesDefault::class.java)
    }

    /**
     * Generates a unique, non-existent file path based on the input file.
     *
     * If the path already exists, it appends a numeric counter (e.g., "_1", "_2") to the filename.
     *
     * @param file The desired base file.
     * @return A unique [File] object that does not currently exist.
     */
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

    /**
     * Deletes all files immediately contained within the specified directory.
     *
     * @param directory The directory to clear.
     */
    override fun clearDirectory(directory: File) {
        directory.listFiles()?.forEach {
            it.delete()
            logger.info("Deleted ${it.name}")
        }
    }

    /**
     * Schedules the specified file or directory to be opened by the default system application when the JVM exits.
     *
     * @param file The file or directory to open.
     */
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

    /**
     * Checks if the given file or directory is empty (has a length of 0 bytes or contains no files with data).
     *
     * @param file The file or directory to check.
     * @return `true` if the file/directory is empty, `false` otherwise.
     */
    override fun areItEmpty(file: File): Boolean {
        return if (file.walk().count { it.length() != 0L } == 0) {
            logger.warn("-- The file ${file.name} is empty! It will be ignored! --")
            true
        } else {
            false
        }
    }

    /**
     * Prepares an output directory based on the input file's name and schedules it to open on exit.
     *
     * @param inputFile The base file used to determine the directory name.
     * @return The prepared directory.
     * @throws IllegalStateException If the directory cannot be created.
     */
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

    /**
     * Checks if there is enough usable disk space in the destination directories of the given files
     * to write a specified amount of data.
     *
     * @param requiredSpaceBytes The required space in bytes.
     * @param files A collection of files whose destination directories will be checked.
     * @return `true` if there is enough space, `false` otherwise.
     */
    override fun hasEnoughSpace(
        requiredSpaceBytes: Long,
        files: Collection<File>,
        requiredTempSpaceBytes: Long,
    ): Boolean {
        val enoughOutputSpace = requiredSpaceBytes <= OutputPathResolver.minimumUsableSpace(files)
        if (!enoughOutputSpace) return false

        if (requiredTempSpaceBytes > 0L) {
            val tempDir = File(System.getProperty("java.io.tmpdir"))
            val usableTempSpace = tempDir.usableSpace
            logger.info("Checking temp space: required {} bytes, usable {} bytes on {}", requiredTempSpaceBytes, usableTempSpace, tempDir.absolutePath)
            return requiredTempSpaceBytes <= usableTempSpace
        }

        return true
    }
}
