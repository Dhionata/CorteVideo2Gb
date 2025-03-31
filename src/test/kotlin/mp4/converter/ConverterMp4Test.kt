package mp4.converter

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class ConverterMp4Test {
    private val file: File = TODO("Implement your")
    private val converterMp4: ConverterMp4 = FfmpegConverterMp4()

    @Test
    fun convertToMp4Test() {
        Assertions.assertDoesNotThrow {
            converterMp4.convertToMp4(file)
        }
    }
}
