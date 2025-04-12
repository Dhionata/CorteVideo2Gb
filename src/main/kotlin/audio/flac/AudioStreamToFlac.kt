package audio.flac

import data.streams.Streams // Assuming Streams interface exists for context
import data.streams.audio.AudioStream
import java.io.File

/**
 * Defines a contract for components responsible for converting audio streams within a media file
 * to the FLAC (Free Lossless Audio Codec) format.
 *
 * This is often used as an intermediate step when the original audio codec is unsupported
 * by subsequent processing tools or when a lossless temporary format is required.
 * Implementations typically handle the detection of streams and the conversion process,
 * potentially using external tools like FFmpeg (see [FfmpegAudioStreamToFlac]).
 */
interface AudioStreamToFlac {

    /**
     * Converts all audio streams within the input file that are deemed "unsupported"
     * (based on the implementation's criteria, often determined via [Streams] implementations)
     * into separate temporary FLAC files.
     *
     * These generated FLAC files are typically intended for intermediate processing and
     * may be marked for deletion upon application exit by the implementation.
     *
     * @param inputFile The media file containing the audio streams.
     * @return A [Set] of [File] objects, each representing a temporary FLAC file
     *         created from an unsupported audio stream. Returns an empty set if no
     *         unsupported streams are found or if conversion fails for all.
     * @see FfmpegAudioStreamToFlac.convertToFlacAllUnsupported
     */
    fun convertToFlacAllUnsupported(
        inputFile: File,
    ): Set<File>

    /**
     * Converts a single, specifically identified audio stream from the input file
     * into a temporary FLAC file.
     *
     * This is useful when only one stream needs to be processed or extracted in FLAC format.
     * The generated FLAC file is typically temporary and may be marked for deletion
     * upon application exit by the implementation.
     *
     * @param inputFile The media file containing the audio stream.
     * @param streamIndexToConvert The index (as a String, e.g., "a:0", "1") of the specific
     *                             audio stream to convert. Implementations need to parse this index
     *                             appropriately (e.g., using FFmpeg's stream specifiers).
     * @return The [File] object representing the created temporary FLAC file if conversion
     *         is successful, or `null` if the stream doesn't exist or conversion fails.
     * @see FfmpegAudioStreamToFlac.convertSpecificStreamToFLAC
     */
    fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
    ): File?

    /**
     * Analyzes the audio streams in the input file and adds the appropriate FFmpeg `-map` arguments
     * (or equivalent for other tools) to the provided `commandList` list to include all audio
     * streams in a subsequent operation.
     *
     * This method typically needs to differentiate between supported and unsupported streams.
     * - For supported streams, it might map directly from the original input file (e.g., "-map 0:a:1").
     * - For unsupported streams (which are assumed to have been converted to temporary FLAC files
     *   by methods like [convertToFlacAllUnsupported]), it maps from the corresponding temporary
     *   input file (e.g., "-map 1:a:0", assuming the first FLAC file is input 1).
     *
     * The implementation requires context, often established by prior calls to conversion methods,
     * to know which temporary files correspond to which original streams.
     *
     * @param inputFile The original media file being processed.
     * @param commandList A mutable list representing a command (like FFmpeg) being built.
     *                      This list will be modified by adding the necessary mapping arguments
     *                      for all audio streams.
     * @return A list of all [AudioStream] objects detected in the `inputFile`, providing metadata
     *         about the streams being mapped.
     * @see FfmpegAudioStreamToFlac.mapToAudioStream
     */
    fun mapToAudioStream(
        inputFile: File,
        commandList: MutableList<String>,
    ): List<AudioStream>
}
