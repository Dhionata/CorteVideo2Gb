package merge

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class AudioMergerTest {
    private val file1: File = File(
        "D:\\Mufasa.The.Lion.King.2024.Hybrid.2160p.WEB-DL.DV.HDR.DDP5.1.Atmos.H265-AOC\\Mufasa.The.Lion.King.2024.Hybrid.2160p.WEB-DL.DV.HDR.DDP5.1" +
                ".Atmos.H265-AOC.mkv"
    )
    private val file2: File = File("D:\\Mufasa.O..Rei.Leao.2024.1080p.FULL.HD.WEB-DL.DUAL.5.1\\Mufasa.O..Rei.Leao.2024.1080p.FULL.HD.WEB-DL.DUAL.5.1.mkv")
    private val audioMerger: AudioMerger = FfprobeAudioMerger()

    @Test
    fun mergeTest() {
        Assertions.assertDoesNotThrow { audioMerger.merge(file1, file2) }
    }
}
