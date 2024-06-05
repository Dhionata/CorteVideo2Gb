import ffprobe.FfprobeAudioMerger
import interfaces.AudioMerger
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class AudioMergerTest {
    private val file1: File = TODO("Implement your")
    private val file2: File = TODO("Implement your")
    private val audioMerger: AudioMerger = FfprobeAudioMerger()

    @Test
    fun mergeTest() {
        Assertions.assertDoesNotThrow { audioMerger.merge(file1, file2) }
    }
}
