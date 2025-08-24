package data.streams

import data.streams.audio.AudioStream
import java.io.File

/**
 * Defines a contract for components capable of analyzing and extracting information
 * about the audio and video streams contained within a media file.
 *
 * Implementations of this interface typically utilize external tools
 * (like ffprobe or mediainfo) to inspect the file and provide
 * structured data about each stream found.
 *
 * @see StreamsDefault An abstract base class providing common functionality.
 * @see FfprobeStreams A concrete implementation using ffprobe.
 * @see MediainfoStreams A concrete implementation using mediainfo.
 */
interface Streams {

    /**
     * Defines a set of audio codec names considered "supported".
     *
     * This set is often used by implementations (as in [getUnsupportedAudioStreams])
     * to determine which audio streams might require conversion or special handling
     * versus those that can be directly mapped or processed.
     *
     * The default implementation provides a common list of codecs, but specific
     * implementations can override this set if needed.
     */
    val supportedAudioCodecs: Set<String>
        get() = setOf(
            "aac",        // Advanced Audio Codec
            "mp3",        // MPEG-1 Audio Layer 3
            "ac3",        // Dolby Digital
            "eac3",       // Dolby Digital Plus
            "alac",       // Apple Lossless Audio Codec
            "opus",       // Opus
            "mp2",        // MPEG Layer II Audio
            "pcm_s16le",  // PCM Signed 16-bit Little Endian
            "pcm_s24le",  // PCM Signed 24-bit Little Endian
            "amr_nb",     // Adaptive Multi-Rate Narrow Band
            "amr_wb",     // Adaptive Multi-Rate Wide Band
            "flac",       // Free Lossless Audio Codec
            "dts",        // Digital Theater Systems
        )

    val unsupportedSubtitleExtensionsForHardcoding: Set<String>
        get() = setOf("sub", "idx", "sup")

    /**
     * Retrieves raw information about all streams (audio, video, subtitles, etc.)
     * found in the specified media file.
     *
     * The specific implementation will determine which external tool to use and how
     * to parse its output. The result is typically a list where each map
     * represents a single stream and contains raw key-value pairs as
     * returned by the analysis tool.
     *
     * @param file The media file to be analyzed.
     * @return A list of maps, where each map contains the raw properties of a single stream.
     *         Returns an empty list if no streams are found or if the analysis fails
     *         (although implementations might throw exceptions upon tool failure).
     */
    fun getStreamsInfo(file: File): List<Map<String, String>>

    /**
     * Retrieves structured information about all *audio* streams found
     * in the specified media file.
     *
     * Implementations typically call [getStreamsInfo] internally, filter
     * the results to include only audio streams, and then convert
     * the raw data into more user-friendly [AudioStream] objects.
     *
     * @param file The media file to be analyzed.
     * @return A list of [AudioStream] objects, each representing a unique audio stream.
     *         Returns an empty list if no audio streams are detected.
     * @see AudioStream
     */
    fun getAudioStreams(file: File): List<AudioStream>

    /**
     * Identifies and returns a list of audio streams whose codecs are *not*
     * present in the [supportedAudioCodecs] set.
     *
     * This is useful for determining which audio streams might need to be converted
     * to a compatible format before further processing.
     * Implementations like [StreamsDefault] also filter out streams with invalid indices.
     *
     * @param file The media file to be analyzed.
     * @return A list of [AudioStream] objects representing the audio streams with unsupported codecs.
     * @see supportedAudioCodecs
     */
    fun getUnsupportedAudioStreams(file: File): List<AudioStream>

    /**
     * Retrieves information about the primary *video* stream (usually the first one found)
     * in the specified media file.
     *
     * Implementations typically call [getStreamsInfo] and return the first stream
     * identified as video (e.g., by checking `codec_type` or `@type` keys).
     *
     * @param file The media file to be analyzed.
     * @return A map containing the properties (key-value pairs) of the first video stream found.
     * @throws NoSuchElementException (or similar) Implementations may throw an exception if
     *                                no video stream is found in the file.
     */
    fun getVideoStream(file: File): Map<String, String>

    /**
     * Calculates and returns the duration of the primary video stream in seconds.
     *
     * Implementations generally obtain the video stream (using [getVideoStream]),
     * extract the duration information from common metadata fields (like `duration` or `tags.DURATION`),
     * and convert it to a numeric value in seconds, handling different duration string formats.
     *
     * @param file The media file to be analyzed.
     * @return The duration of the video stream in seconds as a [Double]. May return 0.0
     *         or throw an exception if the duration cannot be determined or parsed.
     * @throws NoSuchElementException (or similar) May be thrown if no video stream is found.
     */
    fun getVideoStreamDurationInSeconds(file: File): Double

    /**
     * Checks if a given external subtitle file format is supported for hardcoding.
     *
     * This check is based on the file extension. It is primarily used to identify
     * image-based subtitle formats (like VobSub .sub/.idx or PGS .sup), which
     * cannot be burned into the video using standard text-based subtitle filters
     * in FFmpeg.
     *
     * @param subtitleFile The external subtitle file to check.
     * @return `true` if the subtitle format is considered supported for hardcoding (e.g., text-based),
     *         `false` otherwise (e.g., image-based).
     * @see unsupportedSubtitleExtensionsForHardcoding
     */
    fun isSubtitleExtensionSupportedForHardcoding(subtitleFile: File): Boolean {
        return subtitleFile.extension.lowercase() !in unsupportedSubtitleExtensionsForHardcoding
    }
}
