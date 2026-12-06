package download.m3u8

import data.command.ExecutableResolver
import dependencies.installer.ToolDownloadException
import dependencies.installer.ToolDownloader
import org.slf4j.LoggerFactory
import java.io.File

/**
 * Default [YtDlpExecutableProvider] that ensures a verified `yt-dlp.exe` binary via [ToolDownloader]
 * on Windows (with PATH fallback), and resolves `yt-dlp` from PATH on other platforms.
 */
class DefaultYtDlpExecutableProvider(
    private val toolDownloader: ToolDownloader,
) : YtDlpExecutableProvider {
    companion object {
        private val logger = LoggerFactory.getLogger(DefaultYtDlpExecutableProvider::class.java)
    }

    override fun resolveExecutable(): String {
        val isWindows = System.getProperty("os.name").contains("win", ignoreCase = true)
        if (!isWindows) {
            return ExecutableResolver.resolve(arrayOf("yt-dlp"))[0]
        }

        return try {
            toolDownloader.ensureYtDlpIsDownloaded().absolutePath
        } catch (e: ToolDownloadException) {
            logger.warn("Could not download yt-dlp via ToolDownloader ({}); checking PATH fallback.", e.message)
            val resolved = ExecutableResolver.resolve(arrayOf("yt-dlp"))[0]
            if (File(resolved).isFile) {
                resolved
            } else {
                throw e
            }
        }
    }
}
