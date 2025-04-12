package video.combine

import java.io.File

/**
 * Defines a contract for components responsible for combining a video stream
 * from a primary source file with one or more audio streams provided as
 * separate FLAC files into a new output file.
 *
 * Implementations are expected to:
 * 1.  Accept a single source file containing the video stream and potentially metadata.
 * 2.  Accept a set of external files, each containing an audio stream in FLAC format.
 * 3.  Allow the user to select a target video codec for the output.
 * 4.  Construct and execute a command (typically using FFmpeg) to:
 *     a. Map the video stream from the source `videoFile`.
 *     b. Re-encode the video stream using the selected codec and appropriate quality settings.
 *     c. Map the audio streams from the provided `flacFiles`. The number and order of these
 *        streams often correspond to the original audio streams in `videoFile`, even though
 *        the audio *data* comes from the FLACs.
 *     d. Copy the audio streams from the `flacFiles` without re-encoding (`-c:a copy`).
 *     e. Optionally, copy metadata from the source `videoFile`.
 *     f. Generate a new output file (e.g., MP4 container).
 *
 * This process is useful when audio streams have been processed or replaced externally
 * (e.g., converted to FLAC, normalized) and need to be recombined with the original video.
 *
 * @see FfmpegVideoFlacCombiner An example implementation using FFmpeg. It utilizes:
 *                              - [ui.userNotifier.UserNotifier] for codec selection.
 *                              - [video.codecs.CodecsProvider] to list available codecs.
 *                              - [audio.flac.AudioStreamToFlac] to get information about the
 *                                original audio stream structure for mapping purposes.
 *                              - [data.command.CommandRunner] to execute the FFmpeg command.
 *                              - [data.fileUtilities.FileUtilities] for output filename generation.
 */
interface VideoFlacCombiner {

    /**
     * Combines the video stream from `videoFile` (re-encoded) with the audio streams
     * from `flacFiles` (copied directly) into a new media file.
     *
     * The video stream from `videoFile` is processed and re-encoded using a codec
     * selected by the user. The audio streams are taken directly from the provided
     * `flacFiles` and are typically copied into the output container without modification.
     * Metadata from the original `videoFile` is usually preserved.
     *
     * @param videoFile The source [File] containing the video stream to be used.
     *                  Its metadata may be copied, and its original audio stream
     *                  structure is often used to determine the mapping indices for the
     *                  incoming `flacFiles`. The original audio data within this file
     *                  is effectively replaced by the content of `flacFiles`.
     * @param flacFiles A [Set] of [File] objects, where each file is expected to contain
     *                  a single audio stream in FLAC format. These audio streams will be
     *                  multiplexed (muxed) into the output file. The number of files
     *                  should typically match the number of audio streams intended for the output.
     * @return A [File] object representing the newly created output file containing the
     *         re-encoded video and the copied FLAC audio streams. Implementations
     *         usually generate a unique filename based on the `videoFile` name
     *         (e.g., `originalName_processed.mp4`).
     * @see FfmpegVideoFlacCombiner.combine Where the specific FFmpeg command is constructed
     *                                     and executed for this operation.
     */
    fun combine(videoFile: File, flacFiles: Set<File>): File
}
