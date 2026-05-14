package video

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test
import support.RecordingCommandRunner
import video.codecs.CodecsProvider
import video.codecs.FfmpegCodecsProvider

class CodecsProviderTest {
    @Test
    fun testGetAvailableCodecs() {
        val output =
            """
            Encoders:
             ------
             V..... libx264 H.264
             A..... aac AAC
            """.trimIndent()

        val codecsProvider: CodecsProvider = FfmpegCodecsProvider(RecordingCommandRunner(output = output))

        assertArrayEquals(arrayOf("libx264", "aac"), codecsProvider.getAvailableCodecs())
    }
}
