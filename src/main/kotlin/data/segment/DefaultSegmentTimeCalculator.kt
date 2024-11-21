package data.segment

import java.util.logging.Logger
import kotlin.math.pow

class DefaultSegmentTimeCalculator : SegmentTimeCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateSegmentTime(bitrate: Double): Double {
        val targetSizeBits = 1.7 * 8 * 1024.0.pow(3) //(GB)
        val segmentTime = targetSizeBits / bitrate
        return segmentTime.also { logger.info("Calculated segment time: $it") }
    }

    override fun parseTimeToSeconds(timeString: String): Double {
        val parts = timeString.split(":")

        if (parts.size != 3) {
            throw RuntimeException("Invalid time string: $timeString")
        }
        val hours = parts[0].toDouble()
        val minutes = parts[1].toDouble()
        val seconds = parts[2].toDouble()
        return hours * 3600 + minutes * 60 + seconds
    }

    override fun extractDurationFromKey(durationKey: String): Double {
        val durationRegex = """(\d{2}:\d{2}:\d{2}(?:\.\d+)?)""".toRegex() // Captura HH:MM:SS.mmm
        val durationMatch = durationRegex.find(durationKey)?.groupValues?.getOrNull(1)

        return try {
            if (durationMatch != null) {
                DefaultSegmentTimeCalculator().parseTimeToSeconds(durationMatch)
            } else {
                throw RuntimeException("Invalid duration format: $durationKey")
            }
        } catch (e: Exception) {
            logger.warning(e.message)
            0.0
        }
    }
}
