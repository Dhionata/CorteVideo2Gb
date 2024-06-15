package data

import interfaces.SegmentTimeCalculator
import java.util.logging.Logger
import kotlin.math.pow

class DefaultSegmentTimeCalculator : SegmentTimeCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateSegmentTime(bitrate: Double): Double {
        val targetSizeBits = 1.7 * 8 * 1024.0.pow(3)
        val segmentTime = targetSizeBits / bitrate
        return segmentTime.also { logger.info("Calculated segment time: $it") }
    }
}
