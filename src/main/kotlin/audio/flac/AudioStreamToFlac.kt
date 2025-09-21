package audio.flac

import data.streams.audio.AudioStream
import java.io.File

/**
 * Defines a contract for components responsible for converting audio streams within a media file
 * to the FLAC (Free Lossless Audio Codec) format.
 */
interface AudioStreamToFlac {

    /**
     * Converts a given list of audio streams into separate temporary FLAC files.
     *
     * These generated FLAC files are typically intended for intermediate processing and
     * should be marked for deletion upon application exit.
     *
     * @param streamsToConvert The list of [AudioStream] objects to be converted.
     * @param originalFile The original media file from which the streams originate.
     * @return A map where keys are the original stream indices and values are the [File] objects
     *         representing the temporary FLAC files. Returns an empty map if no streams are converted.
     */
    fun convertToFlac(
        streamsToConvert: List<AudioStream>,
        originalFile: File,
    ): Map<String, File>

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
     * Adds the appropriate FFmpeg `-map` arguments to the provided `commandList` to include all audio
     * streams in a subsequent operation.
     *
     * This method differentiates between original streams and those converted to FLAC.
     * - For streams present in the `flacFiles` map, it maps from the corresponding temporary FLAC file.
     * - For other streams, it maps directly from the original input file (assumed to be input 0).
     *
     * @param allAudioStreams A list of all [AudioStream] objects detected in the original file.
     * @param flacFiles A map linking original stream indices to their temporary FLAC [File] objects.
     * @param commandList A mutable list representing an FFmpeg command being built. This list will be
     *                    modified by adding the necessary mapping arguments.
     */
    fun mapAudioStreams(
        allAudioStreams: List<AudioStream>,
        flacFiles: Map<String, File>,
        commandList: MutableList<String>,
    )
}
