package download.m3u8

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class M3u8UrlValidatorTest {
    private val validator = M3u8UrlValidator()

    @Test
    fun parseAndValidateAcceptsMultilineHttpAndHttpsUrlsAndDeduplicatesInOrder() {
        val raw = """
              https://cdn.example.com/live/master.m3u8?token=abc&exp=123

            http://stream.example.org/hls/manifest?id=42
            https://cdn.example.com/live/master.m3u8?token=abc&exp=123
        """.trimIndent()

        val result = validator.parseAndValidate(raw)

        assertEquals(
            listOf(
                "https://cdn.example.com/live/master.m3u8?token=abc&exp=123",
                "http://stream.example.org/hls/manifest?id=42",
            ),
            result
        )
    }

    @Test
    fun parseAndValidateRejectsBlankInput() {
        assertThrows(IllegalArgumentException::class.java) {
            validator.parseAndValidate("   \n\t  ")
        }
    }

    @Test
    fun validateUrlRejectsDisallowedSchemesAndLocalPaths() {
        val invalidInputs = listOf(
            "file:///C:/videos/playlist.m3u8",
            "ftp://example.com/stream.m3u8",
            "C:\\videos\\playlist.m3u8",
            "https:///missing-host.m3u8",
            "https://example.com/has space.m3u8",
            "https://example.com/crlf\r\ninjection.m3u8",
            "not a url",
        )

        invalidInputs.forEach { invalid ->
            assertThrows(IllegalArgumentException::class.java, { validator.validateUrl(invalid) }, "Expected rejection for: $invalid")
        }
    }

    @Test
    fun validateOptionalHeaderReturnsNullForBlankAndRejectsCrlf() {
        assertNull(validator.validateOptionalHeader(null))
        assertNull(validator.validateOptionalHeader("   "))
        assertEquals("https://site.example.com/", validator.validateOptionalHeader("  https://site.example.com/  "))

        assertThrows(IllegalArgumentException::class.java) {
            validator.validateOptionalHeader("https://site.example.com/\r\nX-Injected: 1")
        }
        assertThrows(IllegalArgumentException::class.java) {
            validator.validateOptionalHeader("Agent\nEvil")
        }
    }
}
