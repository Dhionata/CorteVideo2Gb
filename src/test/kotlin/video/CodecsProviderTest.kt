package video

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider

class CodecsProviderTest {

    private val codecsProvider: CodecsProvider = FfmpegCodecsProvider()

    @Test
    fun testGetAvailableCodecs() {
        assertDoesNotThrow {
            codecsProvider.getAvailableCodecs()
        }
    }
}
