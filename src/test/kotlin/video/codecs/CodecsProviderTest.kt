package video.codecs

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Test
import support.RecordingCommandRunner

class CodecsProviderTest {
    @Test
    fun testGetAvailableCodecs() {
        val output =
            """
            Encoders:
             ------
             V..... hevc_nvenc HEVC NVENC
             A..... flac FLAC
            """.trimIndent()

        val codecsProvider: CodecsProvider = FfmpegCodecsProvider(RecordingCommandRunner(output = output))

        assertArrayEquals(arrayOf("hevc_nvenc", "flac"), codecsProvider.getAvailableCodecs())
    }
}
