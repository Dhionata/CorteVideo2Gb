package data.timeCalculator

import kotlin.math.pow
import org.slf4j.LoggerFactory

class DefaultTimeCalculator : TimeCalculator {
    companion object {
        private val logger = LoggerFactory.getLogger(DefaultTimeCalculator::class.java)
    }

    override fun calculateSegmentTime(bitrate: Double): Double {
        val targetSizeBits = 1.7 * 8 * 1024.0.pow(3) //(GB)
        val segmentTime = targetSizeBits / bitrate
        return segmentTime.also { logger.info("Calculated timeCalculator time: $it") }
    }

    override fun calculateSegmentTime(bitrate: Double, targetSizeInBytes: Long): Double {
        val targetSizeBits = targetSizeInBytes * 8.0
        val segmentTime = targetSizeBits / bitrate
        return segmentTime.also { logger.info("Calculated segment time for target size $targetSizeInBytes bytes: $it seconds") }
    }

    override fun parseTimeToSeconds(timeString: String): Double {
        logger.debug("Attempting to parse time string: '$timeString'")
        if (timeString.contains(":")) {
            val parts = timeString.split(":")
            logger.debug("Parsing as colon-separated time. Parts: $parts")
            return when (parts.size) {
                3 -> { // HH:MM:SS
                    val hours = parts[0].toDoubleOrNull() ?: 0.0
                    val minutes = parts[1].toDoubleOrNull() ?: 0.0
                    val seconds = parts[2].toDoubleOrNull() ?: 0.0
                    (hours * 3600 + minutes * 60 + seconds)
                }

                2 -> { // MM:SS
                    val minutes = parts[0].toDoubleOrNull() ?: 0.0
                    val seconds = parts[1].toDoubleOrNull() ?: 0.0
                    (minutes * 60 + seconds)
                }

                else -> {
                    logger.warn("Invalid time string format with colons: $timeString")
                    0.0
                }
            }
        } else {
            logger.debug("Parsing as plain seconds.")
            return timeString.toDoubleOrNull() ?: 0.0
        }
    }

    override fun extractDurationFromKeyToSeconds(durationKey: String): Double {
        val durationRegex = """(\d{2}:\d{2}:\d{2}(?:\.\d+)?)""".toRegex() // HH:MM:SS.mmm
        val durationMatch = durationRegex.find(durationKey)?.groupValues?.getOrNull(1)

        return try {
            if (durationMatch != null) {
                parseTimeToSeconds(durationMatch)
            } else {
                throw RuntimeException("Invalid duration format: $durationKey")
            }
        } catch (e: Exception) {
            logger.warn(e.message, e)
            0.0
        }
    }
}
