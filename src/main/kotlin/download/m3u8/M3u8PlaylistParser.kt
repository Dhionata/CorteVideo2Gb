package download.m3u8

import java.net.URI

/**
 * Pure, zero-I/O parser for HLS M3U8 master and media playlists.
 */
class M3u8PlaylistParser {
    companion object {
        private const val STREAM_INF_TAG = "#EXT-X-STREAM-INF:"
        private const val MEDIA_TAG = "#EXT-X-MEDIA:"
        private const val EXTINF_TAG = "#EXTINF:"

        private val bandwidthRegex = Regex("""(?:^|,)BANDWIDTH=(\d+)""")
        private val averageBandwidthRegex = Regex("""(?:^|,)AVERAGE-BANDWIDTH=(\d+)""")
        private val resolutionRegex = Regex("""(?:^|,)RESOLUTION=(\d+)x(\d+)""", RegexOption.IGNORE_CASE)
    }

    /**
     * Parses a master playlist and selects the highest-quality variant (by bandwidth, then resolution).
     *
     * @param content Raw playlist text.
     * @param baseUrl Base URL used to resolve relative variant URIs.
     * @return The selected [MasterPlaylistSelection], or `null` if [content] is not a master playlist.
     */
    fun parseMasterPlaylist(content: String, baseUrl: String): MasterPlaylistSelection? {
        val lines = content.lines()
        val hasExternalMedia = lines.any { it.trim().startsWith(MEDIA_TAG) }
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return null

        var bestVariantUrl: String? = null
        var bestProgramIndex = -1
        var bestBandwidth = -1L
        var bestPixels = -1L

        var variantIndex = 0
        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            if (line.startsWith(STREAM_INF_TAG)) {
                val attributes = line.substring(STREAM_INF_TAG.length)
                val bandwidth = extractBandwidth(attributes)
                val pixels = extractResolutionPixels(attributes)

                var j = i + 1
                var variantUriLine: String? = null
                while (j < lines.size) {
                    val candidate = lines[j].trim()
                    if (candidate.isNotEmpty() && !candidate.startsWith("#")) {
                        variantUriLine = candidate
                        break
                    }
                    j++
                }

                if (variantUriLine != null) {
                    val resolvedUrl = runCatching { baseUri.resolve(variantUriLine).toString() }.getOrNull()
                    if (resolvedUrl != null && isBetterCandidate(bandwidth, pixels, bestBandwidth, bestPixels, bestVariantUrl)) {
                        bestVariantUrl = resolvedUrl
                        bestProgramIndex = variantIndex
                        bestBandwidth = bandwidth
                        bestPixels = pixels
                    }
                }

                variantIndex++
                i = j + 1
                continue
            }
            i++
        }

        val selectedUrl = bestVariantUrl ?: return null
        return MasterPlaylistSelection(
            variantUrl = selectedUrl,
            programIndex = bestProgramIndex,
            hasExternalMediaRenditions = hasExternalMedia,
        )
    }

    /**
     * Sums all finite positive `#EXTINF:` segment durations in a media playlist.
     *
     * @return Total duration in seconds, or `null` if no valid `#EXTINF:` tags are present.
     */
    fun parseMediaDurationSeconds(content: String): Double? {
        var totalSeconds = 0.0
        var foundSegment = false

        content.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.startsWith(EXTINF_TAG)) {
                val rawValue = line.substring(EXTINF_TAG.length).substringBefore(',').trim()
                val duration = rawValue.toDoubleOrNull()
                if (duration != null && duration.isFinite() && duration > 0.0) {
                    totalSeconds += duration
                    foundSegment = true
                }
            }
        }

        return if (foundSegment && totalSeconds > 0.0 && totalSeconds.isFinite()) totalSeconds else null
    }

    private fun extractBandwidth(attributes: String): Long {
        val peak = bandwidthRegex.find(attributes)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (peak != null) return peak
        return averageBandwidthRegex.find(attributes)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
    }

    private fun extractResolutionPixels(attributes: String): Long {
        val match = resolutionRegex.find(attributes) ?: return 0L
        val width = match.groupValues.getOrNull(1)?.toLongOrNull() ?: return 0L
        val height = match.groupValues.getOrNull(2)?.toLongOrNull() ?: return 0L
        return width * height
    }

    private fun isBetterCandidate(
        bandwidth: Long,
        pixels: Long,
        bestBandwidth: Long,
        bestPixels: Long,
        currentBestUrl: String?,
    ): Boolean {
        if (currentBestUrl == null) return true
        if (bandwidth != bestBandwidth) return bandwidth > bestBandwidth
        return pixels > bestPixels
    }
}
