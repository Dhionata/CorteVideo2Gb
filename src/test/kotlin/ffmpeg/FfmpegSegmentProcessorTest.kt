package ffmpeg

import data.DefaultSegmentTimeCalculator
import ffprobe.FfprobeBitrateCalculator
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class FfmpegSegmentProcessorTest {
    private val file: File = TODO("Implement Yours")
    private val ffmpegSegmentProcessor = FfmpegSegmentProcessor()
    private val segmentTimeCalculator = DefaultSegmentTimeCalculator()
    private val ffprobeBitrateCalculator = FfprobeBitrateCalculator()

    @Test
    fun processSegments() {
        Assertions.assertDoesNotThrow {
            val segmentTime = segmentTimeCalculator.calculateSegmentTime(
                ffprobeBitrateCalculator.calculateBitrate(file)
            )
            ffmpegSegmentProcessor.processSegments(file, segmentTime)
        }
    }
}
