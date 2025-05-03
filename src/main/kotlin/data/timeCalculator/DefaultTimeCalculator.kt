package data.timeCalculator

import data.streams.Streams
import java.io.File
import java.util.logging.Logger
import kotlin.math.pow

class DefaultTimeCalculator : TimeCalculator {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun calculateSegmentTime(bitrate: Double): Double {
        val targetSizeBits = 1.7 * 8 * 1024.0.pow(3) //(GB)
        val segmentTime = targetSizeBits / bitrate
        return segmentTime.also { logger.info("Calculated timeCalculator time: $it") }
    }

    override fun parseTimeToSeconds(timeString: String): Double {
        val parts = timeString.split(":")

        logger.fine("parts: $parts")

        if (parts.size != 3) {
            throw RuntimeException("Invalid time string: $timeString")
        }

        val hours = parts[0].toDouble()
        logger.fine("hours: $hours")

        val minutes = parts[1].toDouble()
        logger.fine("minutes: $minutes")

        val seconds = parts[2].toDouble()
        logger.fine("seconds: $seconds")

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
            logger.warning(e.message)
            0.0
        }
    }

    override fun totalDuration(command: Array<String>, streamsImplementations: Set<Streams>): Double {
        val file: File? = if (command.any { File(it).exists() }) {
            File(command.first { File(it).exists() })
        } else {
            null
        }

        val streamTime = if (file != null && file.isFile) {
            streamsImplementations.firstNotNullOf { streamImplementation ->
                streamImplementation.getVideoStreamDurationInSeconds(file).takeIf { it != 0.0 }
            }
        } else {
            0.0
        }
        return streamTime
    }
}
