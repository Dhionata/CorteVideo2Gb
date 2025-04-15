package video.codecs

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow

class CodecsProviderTest {

    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider()

    @Test
    fun testGetAvailableCodecs() {
        assertDoesNotThrow {
            codecsProvider.getAvailableCodecs()
        }
    }
}
