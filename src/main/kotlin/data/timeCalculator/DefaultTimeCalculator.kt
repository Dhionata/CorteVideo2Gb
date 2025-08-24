package data.timeCalculator

import data.streams.Streams
import java.io.File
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

    override fun parseTimeToSeconds(timeString: String): Double {
        val parts = timeString.split(":")

        logger.debug("parts: $parts")

        if (parts.size != 3) {
            throw RuntimeException("Invalid time string: $timeString")
        }

        val hours = parts[0].toDouble()
        logger.debug("hours: $hours")

        val minutes = parts[1].toDouble()
        logger.debug("minutes: $minutes")

        val seconds = parts[2].toDouble()
        logger.debug("seconds: $seconds")

        return hours * 3600 + minutes * 60 + seconds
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

    override fun getTotalDurationFromCommand(command: Array<String>, streamsImplementations: Set<Streams>): Double {
        val file: File? = command.map { File(it) }.firstOrNull { it.exists() && it.isFile }

        if (file == null) {
            return 0.0
        }

        return getTotalDurationFromFile(file, streamsImplementations)
    }

    override fun getTotalDurationFromFile(file: File, streamsImplementations: Set<Streams>): Double {
        if (!file.exists() || !file.isFile) return 0.0
        return try {
            streamsImplementations.firstNotNullOf {
                it.getVideoStreamDurationInSeconds(file).takeIf { duration -> duration > 0.0 }
            }
        } catch (e: NoSuchElementException) {
            logger.warn("Could not determine a valid duration for ${file.name} from any stream provider.\n${e.message}")
            0.0
        }
    }
}
