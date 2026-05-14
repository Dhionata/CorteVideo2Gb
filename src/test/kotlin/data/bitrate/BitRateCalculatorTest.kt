package data.bitrate

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import support.RecordingCommandRunner

class BitRateCalculatorTest {
    @Test
    fun calculateBitRateReadsVideoBitrateFromJson() {
        val commandRunner =
            RecordingCommandRunner(
                output =
                    """
                    {"streams":[{"codec_type":"video","bit_rate":"123456"}]}
                    """.trimIndent()
            )

        val bitRateCalculator: BitRateCalculator = FfprobeBitrateCalculator(commandRunner)

        assertEquals(123456.0, bitRateCalculator.calculateBitRate(File("video.mkv")))
    }
}
