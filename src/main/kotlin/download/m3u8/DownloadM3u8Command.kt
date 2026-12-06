package download.m3u8

import ApplicationDependencies
import data.fileUtilities.FileUtilities
import org.slf4j.LoggerFactory
import ui.commands.MenuCommand
import ui.commands.SafeRunner
import ui.fileSelector.VideoFileSelector
import ui.userNotifier.UserNotifier
import java.text.MessageFormat
import java.util.*

/**
 * Menu command that collects M3U8 download parameters and downloads streams without re-encoding.
 */
class DownloadM3u8Command(
    private val inputProviderOverride: M3u8DownloadInputProvider? = null,
    private val downloaderOverride: M3u8Downloader? = null,
    private val errorFormatter: M3u8ErrorMessageFormatter = M3u8ErrorMessageFormatter(),
) : MenuCommand {
    private val logger = LoggerFactory.getLogger(DownloadM3u8Command::class.java)

    override fun execute(
        dependencies: ApplicationDependencies,
        fileSelector: VideoFileSelector,
        fileUtilities: FileUtilities,
        userNotifier: UserNotifier,
        messages: ResourceBundle,
    ) {
        val inputProvider = inputProviderOverride ?: dependencies.m3u8DownloadInputProvider
        val downloader = downloaderOverride ?: dependencies.m3u8Downloader

        val request = inputProvider.collectDownloadRequest()
        logger.info(
            "M3U8 download option selected for {} URL(s) into '{}' as .{}",
            request.urls.size,
            request.outputDirectory.absolutePath,
            request.outputFormat.extension
        )

        SafeRunner.runSafe(logger, userNotifier, messages.getString("erro_baixar_m3u8")) {
            val downloadedFiles = try {
                downloader.download(request)
            } catch (e: M3u8DownloadException) {
                val formattedReason = errorFormatter.format(e, messages)
                logger.error("M3U8 download failed ({}): {}", e.failure, e.url, e)
                userNotifier.showError("${messages.getString("erro_baixar_m3u8")}\n$formattedReason")
                return
            }

            val targetToOpen = if (downloadedFiles.size == 1) {
                downloadedFiles.first()
            } else {
                request.outputDirectory
            }
            fileUtilities.openOnExit(targetToOpen)

            val successMessage = MessageFormat.format(
                messages.getString("download_m3u8_concluido"),
                downloadedFiles.size
            )
            userNotifier.showInfo(successMessage)
        }
    }
}
