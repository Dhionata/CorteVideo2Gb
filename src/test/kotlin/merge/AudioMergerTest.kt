package merge

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class AudioMergerTest {
    private val file1: File = TODO("Implement the path to the first file")
    private val file2: File = TODO("Implement the path to the second file")
    private val audioMerger: AudioMerger = FfprobeAudioMerger()

    @Test
    fun mergeTest() {
        Assertions.assertDoesNotThrow { audioMerger.merge(file1, file2) }
    }
}
