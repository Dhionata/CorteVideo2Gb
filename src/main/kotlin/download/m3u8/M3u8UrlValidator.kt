package download.m3u8

import java.net.URI
import java.net.URISyntaxException

/**
 * Parses and validates M3U8 HTTP/HTTPS URLs and optional HTTP headers.
 */
class M3u8UrlValidator {
    companion object {
        private val allowedSchemes = setOf("http", "https")
    }

    /**
     * Splits multiline text into trimmed, non-blank, order-preserving unique URL candidates.
     */
    fun parseUrls(rawInput: String): List<String> {
        return rawInput
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    /**
     * Validates that [url] is a well-formed HTTP or HTTPS URL without control characters or whitespace.
     *
     * @throws IllegalArgumentException if [url] is blank, malformed, or uses a disallowed scheme.
     */
    fun validateUrl(url: String): String {
        val trimmed = url.trim()
        require(trimmed.isNotEmpty()) { "URL cannot be blank." }
        require(trimmed.none { it.isISOControl() || it.isWhitespace() }) {
            "URL contains invalid whitespace or control characters: $trimmed"
        }

        val parsed = try {
            URI(trimmed)
        } catch (e: URISyntaxException) {
            throw IllegalArgumentException("Malformed URL: $trimmed", e)
        }

        val scheme = parsed.scheme?.lowercase()
        require(scheme in allowedSchemes) {
            "Unsupported URL scheme '${parsed.scheme}'. Only HTTP and HTTPS are allowed: $trimmed"
        }

        val host = parsed.host
        require(!host.isNullOrBlank()) {
            "URL must contain a valid host: $trimmed"
        }

        return trimmed
    }

    /**
     * Parses multiline input and validates every URL.
     *
     * @throws IllegalArgumentException if no URLs are present or any URL is invalid.
     */
    fun parseAndValidate(rawInput: String): List<String> {
        val urls = parseUrls(rawInput)
        require(urls.isNotEmpty()) { "At least one M3U8 URL must be provided." }
        return urls.map(::validateUrl)
    }

    /**
     * Validates an optional HTTP header value, rejecting CRLF and null characters to prevent header injection.
     *
     * @return The trimmed header value, or `null` if blank.
     * @throws IllegalArgumentException if the header contains CR, LF, or NUL characters.
     */
    fun validateOptionalHeader(headerValue: String?): String? {
        val trimmed = headerValue?.trim()
        if (trimmed.isNullOrEmpty()) return null
        require(trimmed.none { it == '\r' || it == '\n' || it == '\u0000' }) {
            "HTTP header value cannot contain line breaks or control characters."
        }
        return trimmed
    }
}
