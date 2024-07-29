package ffmpeg

import interfaces.Processor
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class FfmpegProcessorTest {
    private val file: File = TODO("Implement Yours")
    private val ffmpegProcessor: Processor = FfmpegProcessor()

    @Test
    fun process() {
        Assertions.assertDoesNotThrow {
            ffmpegProcessor.processVideo(file)
        }
    }
}
