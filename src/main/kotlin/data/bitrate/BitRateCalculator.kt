package data.bitrate

import java.io.File

/**
 * Defines a contract for components capable of calculating the bitrate of a media file.
 *
 * Implementations are responsible for determining the bitrate, often by inspecting
 * the file's metadata or stream information, potentially using external tools
 * like ffprobe (see [FfprobeBitrateCalculator]).
 *
 * The bitrate is typically expressed in bits per second (bps).
 *
 * @see FfprobeBitrateCalculator An example implementation using ffprobe.
 */
interface BitRateCalculator {

    /**
     * Calculates the bitrate of the specified media file.
     *
     * Implementations might query the overall format bitrate or fall back to
     * analyzing specific streams (like the primary video stream) if the format
     * bitrate is unavailable or zero, as demonstrated in [FfprobeBitrateCalculator].
     *
     * @param file The media file for which to calculate the bitrate.
     * @return The calculated bitrate as a [Double], typically in bits per second (bps).
     *         Returns a positive value on success. A return value of 0.0 or less might
     *         indicate that the bitrate could not be determined or is genuinely zero,
     *         depending on the underlying tool and file characteristics.
     * @see FfprobeBitrateCalculator.calculateBitRate
     */
    fun calculateBitRate(file: File): Double
}
