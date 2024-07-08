package ffprobe

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class FfprobeMkvToMp4Test {
    private val file1: File = TODO("Implement your")

    @Test
    fun convertToMp4() {
        Assertions.assertDoesNotThrow {
            FfprobeMkvToMp4().convertToMp4(file1, file1.parentFile)
        }
    }
}
