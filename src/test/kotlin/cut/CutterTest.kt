package cut

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class CutterTest {
    private val file: File = TODO("Implement Yours")
    private val ffmpegCutter: Cutter = FfmpegCutter()

    @Test
    fun cutTest() {
        Assertions.assertDoesNotThrow {
            ffmpegCutter.cut(file)
        }
    }
}
