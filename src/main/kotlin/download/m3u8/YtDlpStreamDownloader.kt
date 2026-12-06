package download.m3u8

import data.command.CommandRunner
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.io.File

/**
 * [ExternalStreamDownloader] backed by `yt-dlp` and FFmpeg stream copy (zero re-encoding).
 */
class YtDlpStreamDownloader(
    private val commandRunner: CommandRunner,
    private val executableProvider: YtDlpExecutableProvider,
    private val commandBuilder: YtDlpCommandBuilder = YtDlpCommandBuilder(),
) : ExternalStreamDownloader {
    companion object {
        private val logger = LoggerFactory.getLogger(YtDlpStreamDownloader::class.java)
    }

    override fun download(
        url: String,
        outputDirectory: File,
        outputFormat: M3u8OutputFormat,
        customBaseName: String?,
        referer: String?,
        userAgent: String?,
    ): File {
        val executable = try {
            executableProvider.resolveExecutable()
        } catch (e: OperationCancelledException) {
            throw e
        } catch (e: Exception) {
            throw M3u8DownloadException(
                failure = M3u8InspectionFailure.YT_DLP_FAILED,
                url = url,
                message = "Could not initialize yt-dlp: ${e.message}",
                cause = e,
            )
        }

        val command = commandBuilder.build(
            executable = executable,
            url = url,
            outputDirectory = outputDirectory,
            outputFormat = outputFormat,
            customBaseName = customBaseName,
            referer = referer,
            userAgent = userAgent,
        )

        val [_, output] = try {
            logger.info("Executing yt-dlp lossless download for '{}' into '{}'.", url, outputDirectory.absolutePath)
            commandRunner.runCommand(command)
        } catch (e: OperationCancelledException) {
            throw e
        } catch (e: Exception) {
            throw M3u8DownloadException(
                failure = M3u8InspectionFailure.YT_DLP_FAILED,
                url = url,
                message = "yt-dlp failed for URL '$url': ${e.message}",
                cause = e,
            )
        }

        val outputFilePath = output
            .lineSequence()
            .map { it.trim() }
            .filter { it.startsWith(YtDlpCommandBuilder.OUTPUT_PATH_PREFIX) }
            .map { it.removePrefix(YtDlpCommandBuilder.OUTPUT_PATH_PREFIX).trim() }
            .lastOrNull { it.isNotEmpty() }

        val outputFile = outputFilePath?.let(::File)
        if (outputFile == null || !outputFile.exists() || outputFile.length() == 0L) {
            throw M3u8DownloadException(
                failure = M3u8InspectionFailure.YT_DLP_FAILED,
                url = url,
                message = "yt-dlp completed without producing a valid output file for URL: $url",
            )
        }

        logger.info("Successfully downloaded lossless video via yt-dlp to '{}'.", outputFile.absolutePath)
        return outputFile
    }
}
