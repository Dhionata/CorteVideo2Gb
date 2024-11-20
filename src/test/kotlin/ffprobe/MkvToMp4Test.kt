package ffprobe

import mp4.ConverterMp4
import mp4.FfprobeConverterMp4
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class MkvToMp4Test {
    private val file: File = TODO("Implement your")
    private val mkvToMp4: ConverterMp4 = FfprobeConverterMp4()

    @Test
    fun convertToMp4() {
        Assertions.assertDoesNotThrow {
            mkvToMp4.convertToMp4(file)
        }
    }
}
