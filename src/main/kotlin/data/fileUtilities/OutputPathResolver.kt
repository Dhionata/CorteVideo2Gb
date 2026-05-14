package data.fileUtilities

import java.io.File
import java.nio.file.Paths
import org.slf4j.LoggerFactory

object OutputPathResolver {
    private val logger = LoggerFactory.getLogger(OutputPathResolver::class.java)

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

    fun usableSpaceFor(file: File): Long {
        val directory = resolveWritableDirectory(file.parentFile ?: file)
        return directory.usableSpace
    }

    fun minimumUsableSpace(files: Collection<File>): Long {
        if (files.isEmpty()) {
            return resolveWritableDirectory(File(System.getProperty("user.dir"))).usableSpace
        }

        return files.minOf { usableSpaceFor(it) }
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
