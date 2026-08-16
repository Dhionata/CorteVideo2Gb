package data.fileUtilities

import java.awt.Desktop
import java.io.File
import java.util.*
import org.slf4j.LoggerFactory

/**
 * Cross-platform utility for safely opening files or directories using the system's default handler.
 *
 * It prioritizes [Desktop.open] when available, falling back to direct OS process invocation
 * without routing through an intermediate command shell (like `cmd.exe /c`), preventing command
 * injection vulnerabilities on Windows and other platforms.
 */
object SystemFileOpener {
    private val logger = LoggerFactory.getLogger(SystemFileOpener::class.java)

    /**
     * Opens the given file or directory with the system default application.
     *
     * @param file The file or directory to open.
     */
    fun open(file: File) {
        if (!file.exists()) {
            logger.warn("Cannot open non-existing file: {}", file.absolutePath)
            return
        }

        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            try {
                Desktop.getDesktop().open(file)
                logger.info("Opened {} using Desktop API", file.absolutePath)
                return
            } catch (e: Exception) {
                logger.warn("Desktop.open failed for {}: {}. Falling back to OS process.", file.absolutePath, e.message)
            }
        }

        openWithOsProcess(file)
    }

    private fun openWithOsProcess(file: File) {
        val os = System.getProperty("os.name", "").lowercase(Locale.ROOT)
        val path = file.absolutePath

        val command = when {
            os.contains("win") -> listOf("explorer.exe", path)
            os.contains("mac") -> listOf("open", path)
            else -> listOf("xdg-open", path)
        }

        try {
            logger.info("Opening {} via OS process: {}", path, command)
            ProcessBuilder(command).start()
        } catch (e: Exception) {
            logger.error("Failed to open {} with OS command {}: {}", path, command, e.message)
        }
    }
}
