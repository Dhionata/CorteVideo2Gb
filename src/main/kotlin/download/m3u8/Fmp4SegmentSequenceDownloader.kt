package download.m3u8

import data.command.CommandRunner
import org.slf4j.LoggerFactory
import ui.OperationCancelledException
import java.io.BufferedOutputStream
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.time.Duration
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Reconstructs a full video from a numbered fMP4 (`.m4s`) or MPEG-TS (`.ts`) segment sequence
 * by downloading `init` (when fMP4) + sequential segments in parallel batches and remuxing with FFmpeg `-c copy`.
 */
class Fmp4SegmentSequenceDownloader(
    private val commandRunner: CommandRunner,
    private val commandBuilder: M3u8FfmpegCommandBuilder = M3u8FfmpegCommandBuilder(),
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
        .build(),
) : SegmentSequenceDownloader {
    companion object {
        private val logger = LoggerFactory.getLogger(Fmp4SegmentSequenceDownloader::class.java)
        private const val CONNECT_TIMEOUT_SECONDS = 10L
        private const val REQUEST_TIMEOUT_SECONDS = 20L
        private const val BATCH_SIZE = 6
        private const val MAX_SEGMENTS = 20_000
        private const val MAX_RETRIES = 2
        private val validIsoBmffBoxes = setOf("ftyp", "moov", "styp", "free")
    }

    override fun downloadSequence(
        template: SegmentSequenceTemplate,
        outputFile: File,
        outputFormat: M3u8OutputFormat,
        referer: String?,
        userAgent: String?,
    ): File {
        val originalUrl = template.segmentUrl(template.segmentNumber)
        var initBytes: ByteArray? = null
        var segmentZeroConsumedAsInit = false

        if (template.isFmp4) {
            initBytes = findInitSegmentBytes(template, referer, userAgent)
            if (initBytes == null) {
                val segZero = fetchSegmentWithRetry(template.segmentUrl(0), referer, userAgent)
                if (segZero.first in 200..299 && segZero.second != null && isValidIsoBmffHeader(segZero.second!!)) {
                    initBytes = segZero.second
                    segmentZeroConsumedAsInit = true
                    logger.info("Using segment 0 as fMP4 initialization segment.")
                }
            }
            if (initBytes == null) {
                throw M3u8DownloadException(
                    failure = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                    url = originalUrl,
                    message = "Could not locate fMP4 initialization segment for: $originalUrl",
                )
            }
        }

        val startIndex = determineStartIndex(template, segmentZeroConsumedAsInit, referer, userAgent)
            ?: throw M3u8DownloadException(
                failure = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                url = originalUrl,
                message = "Could not locate starting media segment (0 or 1) for: $originalUrl",
            )

        val tempDir = outputFile.absoluteFile.parentFile ?: File(System.getProperty("java.io.tmpdir"))
        val tempExtension = if (template.isFmp4) ".mp4" else ".ts"
        val tempFile = Files.createTempFile(tempDir.toPath(), "m4s_seq_", tempExtension).toFile()
        val executor = Executors.newFixedThreadPool(BATCH_SIZE)

        try {
            var downloadedSegments = 0
            BufferedOutputStream(tempFile.outputStream()).use { output ->
                if (initBytes != null) {
                    output.write(initBytes)
                }

                var currentIndex = startIndex
                var reachedEnd = false

                while (!reachedEnd && downloadedSegments < MAX_SEGMENTS) {
                    val batchIndices = (0 until BATCH_SIZE)
                        .map { currentIndex + it }
                        .takeWhile { (downloadedSegments + (it - currentIndex)) < MAX_SEGMENTS }

                    val futures = batchIndices.map { segIndex ->
                        executor.submit(Callable {
                            segIndex to fetchSegmentWithRetry(template.segmentUrl(segIndex), referer, userAgent)
                        })
                    }

                    for (future in futures) {
                        val [segIndex, result] = future.get()
                        val [statusCode, bytes] = result
                        if (statusCode == 404 || statusCode == 410 || bytes == null || bytes.isEmpty() || looksLikeHtml(bytes)) {
                            logger.info(
                                "Reached end of segment sequence at index {} (HTTP {}, bytes={}).",
                                segIndex,
                                statusCode,
                                bytes?.size ?: 0
                            )
                            reachedEnd = true
                            break
                        }
                        if (statusCode !in 200..299) {
                            throw M3u8DownloadException(
                                failure = M3u8InspectionFailure.HTTP_ERROR,
                                url = template.segmentUrl(segIndex),
                                httpStatusCode = statusCode,
                                message = "HTTP $statusCode while fetching segment $segIndex.",
                            )
                        }
                        output.write(bytes)
                        downloadedSegments++
                    }

                    currentIndex += batchIndices.size
                }
            }

            if (downloadedSegments == 0) {
                throw M3u8DownloadException(
                    failure = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
                    url = originalUrl,
                    message = "No media segments were downloaded for: $originalUrl",
                )
            }

            logger.info(
                "Downloaded {} segment(s) into temporary file '{}'. Remuxing losslessly (-c copy) to '{}'.",
                downloadedSegments,
                tempFile.name,
                outputFile.name
            )

            val remuxCommand = commandBuilder.buildRemuxCommand(tempFile, outputFile, outputFormat)
            try {
                commandRunner.runCommand(remuxCommand)
            } catch (e: OperationCancelledException) {
                deleteQuietly(outputFile)
                throw e
            } catch (e: Exception) {
                deleteQuietly(outputFile)
                throw e
            }

            if (!outputFile.exists() || outputFile.length() == 0L) {
                deleteQuietly(outputFile)
                throw IllegalStateException("Remuxed segment sequence output is empty: ${outputFile.name}")
            }

            return outputFile
        } finally {
            executor.shutdownNow()
            deleteQuietly(tempFile)
        }
    }

    private fun findInitSegmentBytes(
        template: SegmentSequenceTemplate,
        referer: String?,
        userAgent: String?,
    ): ByteArray? {
        for (candidate in template.initSegmentCandidates()) {
            val [status, bytes] = fetchSegmentWithRetry(candidate, referer, userAgent)
            if (status in 200..299 && bytes != null && isValidIsoBmffHeader(bytes)) {
                logger.info("Found fMP4 initialization segment at '{}'.", candidate)
                return bytes
            }
        }
        return null
    }

    private fun determineStartIndex(
        template: SegmentSequenceTemplate,
        segmentZeroConsumedAsInit: Boolean,
        referer: String?,
        userAgent: String?,
    ): Int? {
        if (!segmentZeroConsumedAsInit) {
            val [status0, bytes0] = fetchSegmentWithRetry(template.segmentUrl(0), referer, userAgent)
            if (status0 in 200..299 && bytes0 != null && bytes0.isNotEmpty() && !looksLikeHtml(bytes0)) {
                return 0
            }
        }
        val [status1, bytes1] = fetchSegmentWithRetry(template.segmentUrl(1), referer, userAgent)
        if (status1 in 200..299 && bytes1 != null && bytes1.isNotEmpty() && !looksLikeHtml(bytes1)) {
            return 1
        }
        return null
    }

    private fun fetchSegmentWithRetry(
        url: String,
        referer: String?,
        userAgent: String?,
    ): Pair<Int, ByteArray?> {
        var lastStatus = 0
        for (attempt in 0..MAX_RETRIES) {
            try {
                val requestBuilder = HttpRequest.newBuilder()
                    .uri(URI(url))
                    .timeout(Duration.ofSeconds(REQUEST_TIMEOUT_SECONDS))
                    .GET()

                if (!referer.isNullOrBlank()) {
                    requestBuilder.header("Referer", referer)
                }
                if (!userAgent.isNullOrBlank()) {
                    requestBuilder.header("User-Agent", userAgent)
                }

                val response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofByteArray())
                val status = response.statusCode()
                lastStatus = status

                if (status in 200..299) {
                    return Pair(status, response.body())
                }
                if (status == 404 || status == 410 || status == 403 || status == 401) {
                    return Pair(status, null)
                }
            } catch (e: Exception) {
                logger.debug("Attempt {} failed for segment '{}': {}", attempt + 1, url, e.message)
            }
        }
        return Pair(lastStatus, null)
    }

    private fun isValidIsoBmffHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val boxType = String(bytes, 4, 4, StandardCharsets.US_ASCII)
        return boxType in validIsoBmffBoxes
    }

    private fun looksLikeHtml(bytes: ByteArray): Boolean {
        val prefix = String(bytes, 0, minOf(bytes.size, 64), StandardCharsets.UTF_8).trimStart().lowercase()
        return prefix.startsWith("<!doctype html") || prefix.startsWith("<html")
    }

    private fun deleteQuietly(file: File) {
        if (file.exists() && !file.delete()) {
            logger.warn("Could not delete temporary/incomplete file: {}", file.absolutePath)
        }
    }
}
