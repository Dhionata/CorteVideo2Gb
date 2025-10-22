package data.timeCalculator

/**
 * Defines a contract for components that perform calculations related to time durations,
 * particularly in the context of file files and segmentation.
 *
 * Implementations typically handle:
 * - Calculating appropriate segment durations based on bitrate and target size.
 * - Parsing standard time string formats (e.g., HH:MM:SS) into seconds.
 * - Extracting duration information from potentially complex strings (like command output or metadata).
 * - Determining the total duration of file files using various stream analysis methods.
 *
 * @see DefaultTimeCalculator An example implementation providing these time calculation utilities.
 */
interface TimeCalculator {

    /**
     * Calculates the recommended duration (in seconds) for a file segment
     * based on the provided bitrate, aiming for a predefined target file size.
     *
     * Implementations like [DefaultTimeCalculator] often use a fixed target size
     * (e.g., slightly less than 2GB) to determine how long each segment should be
     * to stay under that limit, given the `bitrate`.
     *
     * @param bitrate The bitrate of the file file, typically in bits per second (bps).
     * @return The calculated segment duration in seconds as a [Double].
     * @see DefaultTimeCalculator.calculateSegmentTime
     */
    fun calculateSegmentTime(bitrate: Double): Double

    /**
     * Calculates the recommended duration (in seconds) for a file segment
     * based on the provided bitrate and a specific target file size.
     *
     * @param bitrate The combined bitrate of the file's streams, in bits per second (bps).
     * @param targetSizeInBytes The desired maximum size for the segment in bytes.
     * @return The calculated segment duration in seconds as a [Double].
     */
    fun calculateSegmentTime(bitrate: Double, targetSizeInBytes: Long): Double

    /**
     * Parses a time string representation into a total number of seconds.
     *
     * Implementations like [DefaultTimeCalculator] typically expect a format like
     * "HH:MM:SS" or "HH:MM:SS.ms" (hours:minutes:seconds.milliseconds) and convert it
     * into a single [Double] value representing the total duration in seconds.
     *
     * @param timeString The time string to parse (e.g., "01:23:45" or "00:05:10.345").
     * @return The total duration in seconds as a [Double].
     * @throws RuntimeException Implementations may throw an exception (like [RuntimeException]
     *                          in [DefaultTimeCalculator]) if the `timeString` does not match
     *                          the expected format.
     * @see DefaultTimeCalculator.parseTimeToSeconds
     */
    fun parseTimeToSeconds(timeString: String): Double

    /**
     * Attempts to find and extract a time duration string (e.g., "HH:MM:SS" or "HH:MM:SS.ms")
     * embedded within a larger input string (`durationKey`) and converts it to seconds.
     *
     * This is useful for parsing duration information from sources like FFmpeg/ffprobe output
     * or metadata fields where the duration might be part of a longer text.
     * Implementations like [DefaultTimeCalculator] use regular expressions to locate the
     * time pattern.
     *
     * @param durationKey The string potentially containing the duration information.
     * @return The extracted duration in seconds as a [Double]. Implementations might return 0.0
     *         or throw an exception if a valid duration string cannot be found or parsed within
     *         the `durationKey`.
     * @see DefaultTimeCalculator.extractDurationFromKeyToSeconds
     */
    fun extractDurationFromKeyToSeconds(durationKey: String): Double
}
