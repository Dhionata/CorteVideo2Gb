package video.reencode

import java.io.File

/**
 * Defines a contract for components responsible for re-encoding a media file.
 *
 * Implementations are expected to:
 * 1.  Accept a single input media file containing video and audio streams.
 * 2.  Allow the user to select a target video codec from available options.
 * 3.  Optionally accept a desired output file size (e.g., in Gigabytes).
 * 4.  If a target size is provided:
 *     a. Determine the duration of the input video.
 *     b. Estimate or retrieve the bitrates of the audio streams.
 *     c. Calculate the required video bitrate to achieve the target total file size,
 *        accounting for the audio bitrates and video duration.
 * 5.  If no target size is provided (or it's invalid), use a default encoding strategy,
 *     typically a constant quality mode (e.g., FFmpeg's `-cq`).
 * 6.  Handle audio streams:
 *     a. Typically copy existing audio streams without re-encoding (`-c:a copy`).
 *     b. Implement specific conversions where necessary (e.g., converting `pcm_bluray`
 *        to `flac` if the output container changes, as seen in [FfmpegFileRecoder]).
 * 7.  Allow the user to specify the desired output file extension.
 * 8.  Construct and execute a command (usually via an external tool like FFmpeg)
 *     to perform the re-encoding with the selected video codec, calculated bitrate/quality,
 *     appropriate presets, and audio handling.
 * 9.  Copy metadata from the original file.
 * 10. Generate a new output file containing the re-encoded video and processed audio.
 *
 * @see FfmpegFileRecoder An example implementation using FFmpeg. It utilizes:
 *                        - [video.codecs.CodecsProvider] to list codecs.
 *                        - [ui.userNotifier.UserNotifier] for user selections (codec, extension).
 *                        - [data.streams.Streams] implementations to get video/audio info.
 *                        - [data.command.CommandRunner] to execute the FFmpeg command.
 *                        - [data.fileUtilities.FileUtilities] for output filename generation.
 */
interface FileRecoder {

    /**
     * Re-encodes the given `inputFile` using a user-selected video codec and
     * either a calculated bitrate (based on `desiredSizeInGB`) or a constant
     * quality setting. Audio streams are typically copied or selectively converted.
     *
     * @param inputFile The source media [File] to be re-encoded. Must contain
     *                  at least one video and one audio stream.
     * @param desiredSizeInGB An optional [Double] specifying the target size for
     *                        the output file in Gigabytes.
     *                        - If `null` or non-positive, a constant quality encoding mode
     *                          (e.g., `-cq:v 0`) is generally used.
     *                        - If positive, the implementation calculates the necessary
     *                          video bitrate (`-b:v`) to approximate this size, considering
     *                          audio stream bitrates and video duration.
     * @return A [File] object representing the newly created, re-encoded output file.
     *         The filename is typically derived from the `inputFile` name with a
     *         suffix (e.g., "_recoded") and the user-specified extension.
     * @throws IllegalArgumentException if the `inputFile` lacks necessary streams,
     *                                  if duration cannot be determined, or if the
     *                                  `desiredSizeInGB` is too small to accommodate
     *                                  even the audio streams.
     * @throws Exception Other exceptions may occur during command execution (e.g.,
     *                   FFmpeg errors, file system issues).
     * @see FfmpegFileRecoder.recodeFile Where the specific FFmpeg command logic,
     *                                   bitrate calculation, and audio handling reside.
     */
    fun recodeFile(inputFile: File, desiredSizeInGB: Double? = null): File
}
