package ffmpeg

import data.DefaultSegmentTimeCalculator
import ffprobe.FfprobeBitrateCalculator
import interfaces.BitrateCalculator
import interfaces.SegmentProcessor
import interfaces.SegmentTimeCalculator
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File

class SegmentProcessorTest {
    private val file: File = TODO("Implement Yours")
    private val segmentProcessor: SegmentProcessor = FfmpegSegmentProcessor()
    private val segmentTimeCalculator: SegmentTimeCalculator = DefaultSegmentTimeCalculator()
    private val bitrateCalculator: BitrateCalculator = FfprobeBitrateCalculator()

    @Test
    fun processSegments() {
        Assertions.assertDoesNotThrow {
            val segmentTime = segmentTimeCalculator.calculateSegmentTime(
                bitrateCalculator.calculateBitrate(file)
            )
            segmentProcessor.processSegments(file, segmentTime)
        }
    }
}
