package ffprobe

import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class ConverterMp4Test {
    private val file: File = TODO("Implement your")
    private val converterMp4: ConverterMp4 = FfmpegConverterMp4()

    @Test
    fun convertToMp4() {
        Assertions.assertDoesNotThrow {
            converterMp4.convertToMp4(file)
        }
    }
}
