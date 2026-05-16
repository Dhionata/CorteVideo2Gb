package mp4.converter

import data.MediaAnalysisResult
import java.io.File

/**
 * Defines a contract for components responsible for converting file files
 * into the MP4 container format.
 *
 * Implementations are expected to handle various aspects of the conversion,
 * including:
 * - Checking if the input file is already a compatible MP4.
 * - Identifying and potentially converting audio streams with codecs unsuitable
 *   for the MP4 container into a compatible format (e.g., AAC, or an intermediate
 *   like FLAC if the toolchain supports it).
 * - Identifying and potentially re-encoding video streams with codecs unsuitable
 *   for the MP4 container.
 * - Using an external tool (like FFmpeg) to perform the remuxing (changing the container)
 *   and any necessary re-encoding.
 * - Mapping the appropriate video and audio streams to the output file.
 * - Ideally, copying compatible streams without re-encoding (`-c copy`) to maintain
 *   quality and improve performance.
 * - Generating a new output file with the `.mp4` extension.
 *
 * @see FfmpegConverterMp4 An example implementation using FFmpeg, handling audio
 *                         conversion via [audio.flac.AudioStreamToFlac], video
 *                         re-encoding via [video.combine.VideoFlacCombiner], and command
 *                         execution via [data.command.CommandRunner].
 */
interface ConverterMp4 {

    /**
     * Converts the given media file into the MP4 container format.
     *
     * If the input `file` is already an MP4 file with compatible audio and video
     * streams, the implementation may return the original file directly.
     * Otherwise, it performs the necessary steps (audio/video conversion, remuxing)
     * to create a new MP4 file.
     *
     * The original input `file` should not be modified.
     *
     * @param file The media file to be converted.
     * @return A [Pair] containing:
     *         - first: The resulting MP4 [File]. This might be the original file if no conversion was needed.
     *         - second: The [MediaAnalysisResult] of the returned file.
     * @see FfmpegConverterMp4.convertToMp4
     */
    fun convertToMp4(file: File): Pair<File, MediaAnalysisResult>
}
