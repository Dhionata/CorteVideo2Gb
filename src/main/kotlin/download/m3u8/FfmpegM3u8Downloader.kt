package download.m3u8

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.OutputPathResolver
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.io.File

/**
 * Unified lossless [M3u8Downloader] orchestrating FFmpeg stream copy (`-c copy`),
 * fMP4/TS numbered segment sequence reconstruction, MPEG-DASH (`.mpd`), and `yt-dlp` extraction
 * for any URL at the highest available resolution without re-encoding.
 */
class FfmpegM3u8Downloader(
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val playlistInspector: M3u8PlaylistInspector = HttpM3u8PlaylistInspector(),
    private val commandBuilder: M3u8FfmpegCommandBuilder = M3u8FfmpegCommandBuilder(),
    private val fileNameResolver: M3u8FileNameResolver = M3u8FileNameResolver(),
    private val urlValidator: M3u8UrlValidator = M3u8UrlValidator(),
    private val segmentUrlResolver: M3u8SegmentUrlResolver = M3u8SegmentUrlResolver(),
    private val segmentSequenceDownloader: SegmentSequenceDownloader = Fmp4SegmentSequenceDownloader(
        commandRunner = commandRunner,
        commandBuilder = commandBuilder,
    ),
    private val externalStreamDownloader: ExternalStreamDownloader? = null,
) : M3u8Downloader {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegM3u8Downloader::class.java)
    }

    override fun download(request: M3u8DownloadRequest): List<File> {
        require(request.urls.isNotEmpty()) { "At least one URL must be provided." }

        val validatedUrls = request.urls.map(urlValidator::validateUrl)
        val referer = urlValidator.validateOptionalHeader(request.referer)
        val userAgent = urlValidator.validateOptionalHeader(request.userAgent)
        val resolvedOutputDir = OutputPathResolver.resolveWritableDirectory(request.outputDirectory)

        val downloadedFiles = mutableListOf<File>()

        validatedUrls.forEachIndexed { index, url ->
            logger.info(
                "Starting lossless download ({}/{}) from '{}' as .{}",
                index + 1,
                validatedUrls.size,
                url,
                request.outputFormat.extension
            )

            val metadata = playlistInspector.inspect(url, referer, userAgent)
            val outputFile = downloadSingleUrl(
                url = url,
                metadata = metadata,
                resolvedOutputDir = resolvedOutputDir,
                request = request,
                index = index,
                totalUrls = validatedUrls.size,
                referer = referer,
                userAgent = userAgent,
            )

            logger.info("Successfully downloaded lossless stream to '{}'.", outputFile.absolutePath)
            downloadedFiles.add(outputFile)
        }

        return downloadedFiles
    }

    private fun downloadSingleUrl(
        url: String,
        metadata: M3u8PlaylistMetadata,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        return when (metadata.sourceType) {
            StreamSourceType.SEGMENT_SEQUENCE -> downloadSegmentSequence(
                url = url,
                metadata = metadata,
                resolvedOutputDir = resolvedOutputDir,
                request = request,
                index = index,
                totalUrls = totalUrls,
                referer = referer,
                userAgent = userAgent,
            )

            StreamSourceType.WEBPAGE_OR_GENERIC -> downloadViaExternalOrFail(
                url = url,
                metadata = metadata,
                resolvedOutputDir = resolvedOutputDir,
                request = request,
                index = index,
                totalUrls = totalUrls,
                referer = referer,
                userAgent = userAgent,
            )

            StreamSourceType.DASH_MANIFEST -> downloadDash(
                url = url,
                metadata = metadata,
                resolvedOutputDir = resolvedOutputDir,
                request = request,
                index = index,
                totalUrls = totalUrls,
                referer = referer,
                userAgent = userAgent,
            )

            StreamSourceType.HLS_PLAYLIST -> downloadHlsWithFallback(
                url = url,
                metadata = metadata,
                resolvedOutputDir = resolvedOutputDir,
                request = request,
                index = index,
                totalUrls = totalUrls,
                referer = referer,
                userAgent = userAgent,
            )
        }
    }

    private fun downloadHlsWithFallback(
        url: String,
        metadata: M3u8PlaylistMetadata,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        when (val failure = metadata.failureReason) {
            M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
            M3u8InspectionFailure.HTML_PAGE_INSTEAD_OF_PLAYLIST,
            M3u8InspectionFailure.NOT_AN_M3U8_PLAYLIST,
                -> {
                if (externalStreamDownloader != null) {
                    return runExternalDownloader(url, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
                }
                throw M3u8DownloadException(
                    failure = failure,
                    url = url,
                    httpStatusCode = metadata.httpStatusCode,
                    message = "Invalid M3U8 source ($failure) for URL: $url",
                )
            }

            M3u8InspectionFailure.HTTP_ERROR, M3u8InspectionFailure.YT_DLP_FAILED, null -> Unit
        }

        return try {
            downloadWithFfmpeg(url, metadata, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
        } catch (e: OperationCancelledException) {
            throw e
        } catch (e: Exception) {
            if (externalStreamDownloader != null) {
                logger.warn("Direct FFmpeg HLS download failed for '{}'; retrying losslessly with yt-dlp.", url, e)
                runExternalDownloader(url, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
            } else {
                throw e
            }
        }
    }

    private fun downloadDash(
        url: String,
        metadata: M3u8PlaylistMetadata,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        if (externalStreamDownloader != null) {
            try {
                return runExternalDownloader(metadata.effectiveUrl, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
            } catch (e: OperationCancelledException) {
                throw e
            } catch (e: Exception) {
                logger.warn("yt-dlp DASH download failed for '{}'; falling back to FFmpeg -f dash -c copy.", url, e)
            }
        }
        return downloadWithFfmpeg(url, metadata, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
    }

    private fun downloadSegmentSequence(
        url: String,
        metadata: M3u8PlaylistMetadata,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        if (metadata.failureReason == M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST) {
            throw M3u8DownloadException(
                failure = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                url = url,
                httpStatusCode = metadata.httpStatusCode,
                message = "Segment URL does not point to a valid playlist or sequence: $url",
            )
        }

        val template = segmentUrlResolver.parseSequenceTemplate(metadata.effectiveUrl)
            ?: throw M3u8DownloadException(
                failure = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                url = url,
                httpStatusCode = metadata.httpStatusCode,
                message = "Could not parse numbered segment template from URL: $url",
            )

        val desiredFile = fileNameResolver.resolveDesiredFile(
            url = url,
            outputDirectory = resolvedOutputDir,
            outputFormat = request.outputFormat,
            customFileName = request.customFileName,
            index = index,
            totalUrls = totalUrls,
        )
        val outputFile = fileUtilities.generateUniqueFileName(desiredFile)
        return segmentSequenceDownloader.downloadSequence(
            template = template,
            outputFile = outputFile,
            outputFormat = request.outputFormat,
            referer = referer,
            userAgent = userAgent,
        )
    }

    private fun downloadViaExternalOrFail(
        url: String,
        metadata: M3u8PlaylistMetadata,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        if (externalStreamDownloader != null) {
            return runExternalDownloader(url, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
        }

        val failure = metadata.failureReason
        if (failure == M3u8InspectionFailure.HTML_PAGE_INSTEAD_OF_PLAYLIST ||
            failure == M3u8InspectionFailure.NOT_AN_M3U8_PLAYLIST ||
            failure == M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST
        ) {
            throw M3u8DownloadException(
                failure = failure,
                url = url,
                httpStatusCode = metadata.httpStatusCode,
                message = "Invalid M3U8 source ($failure) for URL: $url",
            )
        }

        return downloadWithFfmpeg(url, metadata, resolvedOutputDir, request, index, totalUrls, referer, userAgent)
    }

    private fun runExternalDownloader(
        url: String,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        val customBaseName = if (!request.customFileName.isNullOrBlank()) {
            val desired = fileNameResolver.resolveDesiredFile(
                url = url,
                outputDirectory = resolvedOutputDir,
                outputFormat = request.outputFormat,
                customFileName = request.customFileName,
                index = index,
                totalUrls = totalUrls,
            )
            fileUtilities.generateUniqueFileName(desired).nameWithoutExtension
        } else {
            null
        }

        return externalStreamDownloader!!.download(
            url = url,
            outputDirectory = resolvedOutputDir,
            outputFormat = request.outputFormat,
            customBaseName = customBaseName,
            referer = referer,
            userAgent = userAgent,
        )
    }

    private fun downloadWithFfmpeg(
        url: String,
        metadata: M3u8PlaylistMetadata,
        resolvedOutputDir: File,
        request: M3u8DownloadRequest,
        index: Int,
        totalUrls: Int,
        referer: String?,
        userAgent: String?,
    ): File {
        val desiredFile = fileNameResolver.resolveDesiredFile(
            url = url,
            outputDirectory = resolvedOutputDir,
            outputFormat = request.outputFormat,
            customFileName = request.customFileName,
            index = index,
            totalUrls = totalUrls,
        )
        val outputFile = fileUtilities.generateUniqueFileName(desiredFile)
        val ffmpegCommand = commandBuilder.build(
            metadata = metadata,
            outputFile = outputFile,
            outputFormat = request.outputFormat,
            referer = referer,
            userAgent = userAgent,
        )

        try {
            commandRunner.runCommand(ffmpegCommand, totalDuration = metadata.totalDurationSeconds)
        } catch (e: OperationCancelledException) {
            deleteQuietly(outputFile)
            throw e
        } catch (e: Exception) {
            deleteQuietly(outputFile)
            if (metadata.failureReason == M3u8InspectionFailure.HTTP_ERROR && metadata.httpStatusCode != null) {
                throw M3u8DownloadException(
                    failure = M3u8InspectionFailure.HTTP_ERROR,
                    url = url,
                    httpStatusCode = metadata.httpStatusCode,
                    message = "HTTP ${metadata.httpStatusCode} while accessing M3U8 URL: $url",
                    cause = e,
                )
            }
            throw e
        }

        if (!outputFile.exists() || outputFile.length() == 0L) {
            deleteQuietly(outputFile)
            throw IllegalStateException("Downloaded stream file is empty or was not created: ${outputFile.name}")
        }

        return outputFile
    }

    private fun deleteQuietly(file: File) {
        if (file.exists() && !file.delete()) {
            logger.warn("Could not delete incomplete output file: {}", file.absolutePath)
        }
    }
}
