package download.m3u8

import java.net.URI

/**
 * Identifies individual HLS media segment URLs (e.g. `.m4s`, `.ts`, `seg-9-v1-a1.m4s`) and
 * generates candidate sibling `.m3u8` playlist URLs for automatic resolution.
 */
class M3u8SegmentUrlResolver {
    companion object {
        private val segmentExtensions = setOf("m4s", "ts", "m4v", "m4a", "cmfv", "cmfa")
        private val segmentFileNamePattern = Regex(
            """^(?:seg|segment|chunk|frag|init)[-_]?\d.*""",
            RegexOption.IGNORE_CASE
        )
        private val indexedSegmentSuffixPattern = Regex(
            """^(?:seg|segment|chunk|frag)[-_]\d+[-_](.+)\.[^.]+$""",
            RegexOption.IGNORE_CASE
        )
        private val keywordSequencePattern = Regex(
            """^((?:seg|segment|chunk|frag|part|media)[-_]?)(\d+)(.*)\.([a-zA-Z0-9]+)$""",
            RegexOption.IGNORE_CASE
        )
        private val genericSequencePattern = Regex(
            """^([^0-9]*)(\d+)(.*)\.([a-zA-Z0-9]+)$"""
        )
    }

    /**
     * Returns `true` when [url] appears to point to an individual HLS media segment rather than a playlist.
     */
    fun isLikelySegmentUrl(url: String): Boolean {
        val rawPath = runCatching { URI(url).rawPath }.getOrNull().orEmpty()
        val lastSegment = rawPath.substringAfterLast('/', "")
        if (lastSegment.isBlank()) return false

        val dotIndex = lastSegment.lastIndexOf('.')
        val extension = if (dotIndex >= 0 && dotIndex < lastSegment.lastIndex) {
            lastSegment.substring(dotIndex + 1).lowercase()
        } else {
            ""
        }

        if (extension == "m3u8" || extension == "m3u") return false
        if (extension in segmentExtensions) return true

        val baseName = if (dotIndex > 0) lastSegment.substring(0, dotIndex) else lastSegment
        return segmentFileNamePattern.matches(baseName)
    }

    /**
     * Builds an ordered, deduplicated list of candidate `.m3u8` playlist URLs derived from [segmentUrl].
     *
     * Manipulates the raw URL path directly (without rewriting special CDN path characters like `:` or `,`)
     * and validates every candidate with [URI].
     */
    fun buildPlaylistCandidates(segmentUrl: String): List<String> {
        val uri = runCatching { URI(segmentUrl) }.getOrNull() ?: return emptyList()
        val scheme = uri.scheme ?: return emptyList()
        val rawAuthority = uri.rawAuthority ?: return emptyList()
        val rawPath = uri.rawPath ?: return emptyList()
        val rawQuery = uri.rawQuery

        val lastSlash = rawPath.lastIndexOf('/')
        if (lastSlash < 0) return emptyList()

        val fileName = rawPath.substring(lastSlash + 1)
        val currentDirPath = rawPath.substring(0, lastSlash + 1)
        val parentDirPath = resolveParentDirectoryPath(currentDirPath)

        val sameDirNames = buildList {
            indexedSegmentSuffixPattern.matchEntire(fileName)?.groupValues?.getOrNull(1)?.let { suffix ->
                if (suffix.isNotBlank()) {
                    add("index-$suffix.m3u8")
                }
            }
            add("index.m3u8")
            add("playlist.m3u8")
            add("master.m3u8")
            add("manifest.mpd")
        }

        val parentDirNames = if (parentDirPath != null) {
            listOf("master.m3u8", "index.m3u8", "manifest.mpd")
        } else {
            emptyList()
        }

        val baseOrigin = "$scheme://$rawAuthority"
        val candidates = LinkedHashSet<String>()

        fun addCandidate(dirPath: String, name: String) {
            val withoutQuery = "$baseOrigin$dirPath$name"
            if (!rawQuery.isNullOrBlank()) {
                val withQuery = "$withoutQuery?$rawQuery"
                if (isValidUri(withQuery)) candidates.add(withQuery)
            }
            if (isValidUri(withoutQuery)) candidates.add(withoutQuery)
        }

        sameDirNames.forEach { addCandidate(currentDirPath, it) }
        if (parentDirPath != null) {
            parentDirNames.forEach { addCandidate(parentDirPath, it) }
        }

        return candidates.toList()
    }

    /**
     * Parses a numbered media segment URL (e.g. `.../2160p.av1.mp4/seg-9-v1-a1.m4s`) into a
     * [SegmentSequenceTemplate] so sequential segments can be reconstructed when no manifest exists.
     */
    fun parseSequenceTemplate(segmentUrl: String): SegmentSequenceTemplate? {
        val uri = runCatching { URI(segmentUrl) }.getOrNull() ?: return null
        val scheme = uri.scheme ?: return null
        val rawAuthority = uri.rawAuthority ?: return null
        val rawPath = uri.rawPath ?: return null

        val lastSlash = rawPath.lastIndexOf('/')
        if (lastSlash < 0) return null

        val fileName = rawPath.substring(lastSlash + 1)
        val match = keywordSequencePattern.matchEntire(fileName)
            ?: genericSequencePattern.matchEntire(fileName)
            ?: return null

        val prefix = match.groupValues[1]
        val numberStr = match.groupValues[2]
        val number = numberStr.toIntOrNull() ?: return null
        val suffix = match.groupValues[3]
        val ext = match.groupValues[4]
        if (ext.equals("m3u8", ignoreCase = true) || ext.equals("m3u", ignoreCase = true) || ext.equals("mpd", ignoreCase = true)) {
            return null
        }

        val padWidth = if (numberStr.length > 1 && numberStr.startsWith('0')) numberStr.length else 0
        val currentDirPath = rawPath.substring(0, lastSlash + 1)
        val originAndDir = "$scheme://$rawAuthority$currentDirPath"

        return SegmentSequenceTemplate(
            originAndDir = originAndDir,
            filePrefix = prefix,
            segmentNumber = number,
            padWidth = padWidth,
            fileSuffix = suffix,
            extension = ext,
            rawQuery = uri.rawQuery,
        )
    }

    private fun resolveParentDirectoryPath(currentDirPath: String): String? {
        val withoutTrailingSlash = currentDirPath.removeSuffix("/")
        if (withoutTrailingSlash.isEmpty()) return null
        val prevSlash = withoutTrailingSlash.lastIndexOf('/')
        if (prevSlash < 0) return null
        return withoutTrailingSlash.substring(0, prevSlash + 1)
    }

    private fun isValidUri(candidate: String): Boolean = runCatching { URI(candidate) }.isSuccess
}
