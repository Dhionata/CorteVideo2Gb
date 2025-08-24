package data.timeCalculator

import data.streams.Streams
import java.io.File

/**
 * Defines a contract for components that perform calculations related to time durations,
 * particularly in the context of media files and segmentation.
 *
 * Implementations typically handle:
 * - Calculating appropriate segment durations based on bitrate and target size.
 * - Parsing standard time string formats (e.g., HH:MM:SS) into seconds.
 * - Extracting duration information from potentially complex strings (like command output or metadata).
 * - Determining the total duration of media files using various stream analysis methods.
 *
 * @see DefaultTimeCalculator An example implementation providing these time calculation utilities.
 */
interface TimeCalculator {

    /**
     * Calculates the recommended duration (in seconds) for a media segment
     * based on the provided bitrate, aiming for a predefined target file size.
     *
     * Implementations like [DefaultTimeCalculator] often use a fixed target size
     * (e.g., slightly less than 2GB) to determine how long each segment should be
     * to stay under that limit, given the `bitrate`.
     *
     * @param bitrate The bitrate of the media file, typically in bits per second (bps).
     * @return The calculated segment duration in seconds as a [Double].
     * @see DefaultTimeCalculator.calculateSegmentTime
     */
    fun calculateSegmentTime(bitrate: Double): Double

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

    /**
     * Determines the total duration (in seconds) of a media file referenced within a command string array.
     *
     * Implementations like [DefaultTimeCalculator] typically search the `command` array for a string
     * that represents a valid, existing file path. If a file is found, they then iterate through the
     * provided `streamsImplementations` (different strategies for reading media metadata, e.g., using ffprobe).
     * The method attempts to extract the video duration using each `Streams` implementation until one
     * successfully returns a non-zero duration.
     *
     * @param command An array of strings, expected to contain the path to the media file among its elements
     *                (e.g., derived from command-line arguments passed to an application).
     * @param streamsImplementations A set of [Streams] implementations, each providing a potential method
     *                               to extract media duration information from a file. The first implementation
     *                               that returns a valid (non-zero) duration will be used.
     * @return The total duration of the media file in seconds as a [Double]. Returns 0.0 if no valid file path
     *         is found within the `command` array, if the found path doesn't point to a file, or if none of
     *         the provided `streamsImplementations` can successfully determine the duration.
     * @see DefaultTimeCalculator.getTotalDurationFromCommand
     * @see Streams.getVideoStreamDurationInSeconds
     */
    fun getTotalDurationFromCommand(command: Array<String>, streamsImplementations: Set<Streams>): Double

    fun getTotalDurationFromFile(file: File, streamsImplementations: Set<Streams>): Double
}
