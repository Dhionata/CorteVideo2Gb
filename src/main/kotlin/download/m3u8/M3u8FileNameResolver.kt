package download.m3u8

import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Resolves filesystem-safe desired output filenames for M3U8 downloads.
 */
class M3u8FileNameResolver {
    companion object {
        private const val FALLBACK_BASE_NAME = "m3u8_download"
        private const val MAX_BASE_NAME_LENGTH = 120

        private val genericPlaylistNames = setOf(
            "index",
            "master",
            "playlist",
            "manifest",
            "chunklist",
            "prog_index",
            "stream",
            "video",
        )

        private val genericSegmentOrPlaylistPrefixes = Regex(
            """^(?:index|master|playlist|manifest|chunklist|prog_index|seg|segment|chunk|frag|init)[-_].*""",
            RegexOption.IGNORE_CASE
        )

        private val strippableMediaExtensions = listOf(
            ".m3u8", ".m3u", ".m4s", ".ts", ".mp4", ".mkv", ".m4v", ".m4a",
        )

        private val windowsReservedNames = setOf(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9",
        )

        private val illegalCharsRegex = Regex("""[<>:"/\\|?*\u0000-\u001F]""")
        private val whitespaceOrUnderscoreRunsRegex = Regex("""[\s_]+""")
    }

    /**
     * Computes the desired output [File] inside [outputDirectory] with [outputFormat]'s extension.
     */
    fun resolveDesiredFile(
        url: String,
        outputDirectory: File,
        outputFormat: M3u8OutputFormat,
        customFileName: String? = null,
        index: Int = 0,
        totalUrls: Int = 1,
    ): File {
        val rawBaseName = if (!customFileName.isNullOrBlank()) {
            val stripped = stripMatchingExtension(customFileName.trim(), outputFormat.extension)
            val sanitizedCustom = sanitizeBaseName(stripped)
            if (totalUrls > 1) "${sanitizedCustom}_${index + 1}" else sanitizedCustom
        } else {
            deriveBaseNameFromUrl(url)
        }

        val finalBaseName = sanitizeBaseName(rawBaseName)
        return File(outputDirectory, "$finalBaseName.${outputFormat.extension}")
    }

    private fun deriveBaseNameFromUrl(url: String): String {
        val rawPath = runCatching { URI(url).rawPath }.getOrNull().orEmpty()
        val segments = rawPath
            .split('/')
            .mapNotNull { segment ->
                val trimmed = segment.trim()
                if (trimmed.isEmpty()) null else decodeSegment(trimmed)
            }

        if (segments.isEmpty()) return FALLBACK_BASE_NAME

        val lastSegment = stripKnownMediaExtension(segments.last())
        val lastSanitized = sanitizeBaseName(lastSegment, allowBlank = true)

        if (lastSanitized.isNotEmpty() && !isGenericName(lastSanitized)) {
            return lastSanitized
        }

        for (i in segments.size - 2 downTo 0) {
            val candidate = sanitizeBaseName(stripKnownMediaExtension(segments[i]), allowBlank = true)
            if (candidate.isNotEmpty() && !isGenericName(candidate)) {
                return candidate
            }
        }

        return lastSanitized.ifEmpty { FALLBACK_BASE_NAME }
    }

    private fun isGenericName(name: String): Boolean {
        val lower = name.lowercase()
        return lower in genericPlaylistNames || genericSegmentOrPlaylistPrefixes.matches(lower)
    }

    private fun decodeSegment(segment: String): String {
        return runCatching { URLDecoder.decode(segment, StandardCharsets.UTF_8) }
            .getOrDefault(segment)
    }

    private fun stripKnownMediaExtension(name: String): String {
        for (ext in strippableMediaExtensions) {
            if (name.endsWith(ext, ignoreCase = true) && name.length > ext.length) {
                return name.dropLast(ext.length)
            }
        }
        return name
    }

    private fun stripMatchingExtension(name: String, extension: String): String {
        val suffix = ".$extension"
        return if (name.endsWith(suffix, ignoreCase = true) && name.length > suffix.length) {
            name.dropLast(suffix.length)
        } else {
            name
        }
    }

    private fun sanitizeBaseName(raw: String, allowBlank: Boolean = false): String {
        var cleaned = raw
            .replace(illegalCharsRegex, "_")
            .replace(whitespaceOrUnderscoreRunsRegex, "_")
            .trim { it == '.' || it == ' ' || it == '_' }

        if (cleaned.isEmpty()) {
            return if (allowBlank) "" else FALLBACK_BASE_NAME
        }

        if (cleaned.length > MAX_BASE_NAME_LENGTH) {
            cleaned = cleaned.take(MAX_BASE_NAME_LENGTH).trimEnd { it == '.' || it == ' ' || it == '_' }
        }

        if (cleaned.isEmpty()) {
            return if (allowBlank) "" else FALLBACK_BASE_NAME
        }

        val upper = cleaned.uppercase()
        if (upper in windowsReservedNames) {
            cleaned = "_$cleaned"
        }

        return cleaned
    }
}
