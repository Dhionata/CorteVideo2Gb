package download.m3u8

import org.slf4j.LoggerFactory
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.time.Duration

/**
 * HTTP-based [M3u8PlaylistInspector] using JDK's [HttpClient].
 *
 * Inspects HLS (`.m3u8`), MPEG-DASH (`.mpd`), HLS/DASH segment URLs (`.m4s`/`.ts`), and webpage URLs
 * without downloading media segments, classifying each URL into a [StreamSourceType] and computing
 * VOD duration when available.
 */
class HttpM3u8PlaylistInspector(
    private val parser: M3u8PlaylistParser = M3u8PlaylistParser(),
    private val segmentUrlResolver: M3u8SegmentUrlResolver = M3u8SegmentUrlResolver(),
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NORMAL)
        .connectTimeout(Duration.ofSeconds(CONNECT_TIMEOUT_SECONDS))
        .build(),
) : M3u8PlaylistInspector {
    companion object {
        private val logger = LoggerFactory.getLogger(HttpM3u8PlaylistInspector::class.java)
        private const val CONNECT_TIMEOUT_SECONDS = 10L
        private const val REQUEST_TIMEOUT_SECONDS = 15L
        private const val MAX_PLAYLIST_BYTES = 5 * 1024 * 1024
        private const val READ_BUFFER_SIZE = 8192
        private val dashDurationRegex = Regex("""mediaPresentationDuration\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
    }

    override fun inspect(
        url: String,
        referer: String?,
        userAgent: String?,
    ): M3u8PlaylistMetadata {
        return try {
            if (segmentUrlResolver.isLikelySegmentUrl(url)) {
                return inspectFromSegmentUrl(url, referer, userAgent)
            }

            val fetchResult = fetchUrl(url, referer, userAgent)

            if (fetchResult.statusCode !in 200..299) {
                logger.warn("HTTP {} while inspecting URL '{}'.", fetchResult.statusCode, url)
                return M3u8PlaylistMetadata(
                    effectiveUrl = url,
                    failureReason = M3u8InspectionFailure.HTTP_ERROR,
                    httpStatusCode = fetchResult.statusCode,
                    sourceType = StreamSourceType.WEBPAGE_OR_GENERIC,
                )
            }

            val body = fetchResult.body ?: return M3u8PlaylistMetadata(
                effectiveUrl = url,
                failureReason = M3u8InspectionFailure.NOT_AN_M3U8_PLAYLIST,
                sourceType = StreamSourceType.WEBPAGE_OR_GENERIC,
            )

            parseFetchedPlaylist(url, fetchResult.finalUri, body, referer, userAgent)
        } catch (e: Exception) {
            logger.warn("Could not pre-inspect URL '{}': {}. Falling back to direct handling.", url, e.message)
            fallbackMetadata(url)
        }
    }

    private fun inspectFromSegmentUrl(
        segmentUrl: String,
        referer: String?,
        userAgent: String?,
    ): M3u8PlaylistMetadata {
        logger.info("Detected likely HLS/DASH segment URL '{}'. Searching for sibling manifest...", segmentUrl)
        val candidates = segmentUrlResolver.buildPlaylistCandidates(segmentUrl)
        var lastNon2xxStatus: Int? = null

        for (candidate in candidates) {
            val result = runCatching { fetchUrl(candidate, referer, userAgent) }.getOrNull() ?: continue
            if (result.statusCode !in 200..299) {
                lastNon2xxStatus = result.statusCode
                continue
            }
            val body = result.body ?: continue
            if (body.contains("#EXTM3U") || isDashManifest(body)) {
                logger.info("Resolved segment URL '{}' to manifest '{}'.", segmentUrl, result.finalUri)
                return parseFetchedPlaylist(candidate, result.finalUri, body, referer, userAgent)
            }
        }

        if (segmentUrlResolver.parseSequenceTemplate(segmentUrl) != null) {
            logger.info(
                "No sibling manifest found for segment URL '{}'; routing to numbered segment sequence downloader.",
                segmentUrl
            )
            return M3u8PlaylistMetadata(
                effectiveUrl = segmentUrl,
                sourceType = StreamSourceType.SEGMENT_SEQUENCE,
            )
        }

        logger.warn("Could not locate a manifest or sequence template for segment URL '{}'.", segmentUrl)
        return M3u8PlaylistMetadata(
            effectiveUrl = segmentUrl,
            failureReason = M3u8InspectionFailure.SEGMENT_URL_NOT_PLAYLIST,
            httpStatusCode = lastNon2xxStatus,
            sourceType = StreamSourceType.SEGMENT_SEQUENCE,
        )
    }

    private fun parseFetchedPlaylist(
        originalUrl: String,
        finalUri: String,
        body: String,
        referer: String?,
        userAgent: String?,
    ): M3u8PlaylistMetadata {
        if (isDashManifest(body)) {
            val dashDuration = parseDashDurationSeconds(body)
            logger.info("Detected MPEG-DASH (.mpd) manifest (duration={}s).", dashDuration)
            return M3u8PlaylistMetadata(
                effectiveUrl = finalUri,
                totalDurationSeconds = dashDuration,
                sourceType = StreamSourceType.DASH_MANIFEST,
            )
        }

        val masterSelection = parser.parseMasterPlaylist(body, finalUri)
        if (masterSelection != null) {
            val variantDuration = runCatching {
                (val statusCode, val finalUri, val body1 = body) = fetchUrl(masterSelection.variantUrl, referer, userAgent)
                if (statusCode in 200..299) {
                    body1?.let(parser::parseMediaDurationSeconds)
                } else {
                    null
                }
            }.getOrNull()

            return if (masterSelection.hasExternalMediaRenditions) {
                logger.info(
                    "Detected master M3U8 with external media renditions. Using program {} (duration={}s).",
                    masterSelection.programIndex,
                    variantDuration
                )
                M3u8PlaylistMetadata(
                    effectiveUrl = originalUrl,
                    selectedProgramIndex = masterSelection.programIndex,
                    totalDurationSeconds = variantDuration,
                    sourceType = StreamSourceType.HLS_PLAYLIST,
                )
            } else {
                logger.info(
                    "Detected muxed master M3U8. Resolved best variant '{}' (duration={}s).",
                    masterSelection.variantUrl,
                    variantDuration
                )
                M3u8PlaylistMetadata(
                    effectiveUrl = masterSelection.variantUrl,
                    isDirectMediaPlaylist = true,
                    totalDurationSeconds = variantDuration,
                    sourceType = StreamSourceType.HLS_PLAYLIST,
                )
            }
        }

        if (body.contains("#EXTINF:")) {
            val duration = parser.parseMediaDurationSeconds(body)
            logger.info("Detected direct media M3U8 playlist (duration={}s).", duration)
            return M3u8PlaylistMetadata(
                effectiveUrl = finalUri,
                isDirectMediaPlaylist = true,
                totalDurationSeconds = duration,
                sourceType = StreamSourceType.HLS_PLAYLIST,
            )
        }

        if (body.contains("#EXTM3U")) {
            logger.info("Detected valid #EXTM3U playlist without #EXTINF entries; passing to FFmpeg.")
            return M3u8PlaylistMetadata(
                effectiveUrl = finalUri,
                isDirectMediaPlaylist = true,
                sourceType = StreamSourceType.HLS_PLAYLIST,
            )
        }

        val trimmedLower = body.trimStart().take(64).lowercase()
        if (trimmedLower.startsWith("<!doctype html") || trimmedLower.startsWith("<html")) {
            logger.info("Response from '{}' is an HTML webpage; classifying as WEBPAGE_OR_GENERIC.", originalUrl)
            return M3u8PlaylistMetadata(
                effectiveUrl = originalUrl,
                failureReason = M3u8InspectionFailure.HTML_PAGE_INSTEAD_OF_PLAYLIST,
                sourceType = StreamSourceType.WEBPAGE_OR_GENERIC,
            )
        }

        logger.warn("Response from '{}' did not contain a valid #EXTM3U or <MPD header.", originalUrl)
        return M3u8PlaylistMetadata(
            effectiveUrl = originalUrl,
            failureReason = M3u8InspectionFailure.NOT_AN_M3U8_PLAYLIST,
            sourceType = StreamSourceType.WEBPAGE_OR_GENERIC,
        )
    }

    private fun isDashManifest(body: String): Boolean {
        val sample = body.take(2048).lowercase()
        return sample.contains("<mpd")
    }

    private fun parseDashDurationSeconds(body: String): Double? {
        val rawIso = dashDurationRegex.find(body)?.groupValues?.getOrNull(1) ?: return null
        return runCatching {
            val parsed = Duration.parse(rawIso)
            val seconds = parsed.toMillis() / 1000.0
            seconds.takeIf { it.isFinite() && it > 0.0 }
        }.getOrNull()
    }

    private fun fetchUrl(
        url: String,
        referer: String?,
        userAgent: String?,
    ): M3u8HttpFetchResult {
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

        val response = httpClient.send(requestBuilder.build(), HttpResponse.BodyHandlers.ofInputStream())
        val statusCode = response.statusCode()
        val finalUri = response.uri()?.toString() ?: url

        if (statusCode !in 200..299) {
            response.body().use { /* close stream */ }
            return M3u8HttpFetchResult(statusCode = statusCode, finalUri = finalUri, body = null)
        }

        val body = response.body().use { inputStream -> readBoundedUtf8(inputStream) }
        return M3u8HttpFetchResult(statusCode = statusCode, finalUri = finalUri, body = body)
    }

    private fun readBoundedUtf8(inputStream: InputStream): String? {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(READ_BUFFER_SIZE)
        var totalRead = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            totalRead += read
            if (totalRead > MAX_PLAYLIST_BYTES) {
                logger.warn("Playlist response exceeded {} bytes limit; aborting pre-inspection.", MAX_PLAYLIST_BYTES)
                return null
            }
            output.write(buffer, 0, read)
        }
        return output.toString(StandardCharsets.UTF_8)
    }

    private fun fallbackMetadata(url: String): M3u8PlaylistMetadata {
        return M3u8PlaylistMetadata(
            effectiveUrl = url,
            sourceType = StreamSourceType.HLS_PLAYLIST,
        )
    }
}
