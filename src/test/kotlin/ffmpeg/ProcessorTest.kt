package ffmpeg

import cut.Cutter
import cut.FfmpegCutter
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class ProcessorTest {
    private val file: File = TODO("Implement Yours")
    private val ffmpegCutter: Cutter = FfmpegCutter()

    @Test
    fun process() {
        Assertions.assertDoesNotThrow {
            ffmpegCutter.cut(file)
        }
    }
}
