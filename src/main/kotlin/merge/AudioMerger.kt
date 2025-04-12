package merge

import java.io.File

/**
 * Defines a contract for components responsible for merging media content,
 * specifically combining audio streams from two source files with the video
 * stream from one of those files into a single output file.
 *
 * Implementations typically handle:
 * - Identifying video and audio streams in the input files (using tools like ffprobe).
 * - Allowing selection of which video stream and which audio streams to include (often via user interaction).
 * - Potentially converting unsupported audio streams to a compatible format (e.g., FLAC) before merging.
 * - Constructing and executing a command (often using external tools like FFmpeg)
 *   to perform the actual merge operation, usually involving stream mapping (`-map`) and stream copying (`-c copy`).
 * - Generating a new output file containing the merged content without modifying the original files.
 *
 * @see FfprobeAudioMerger An example implementation using FFmpeg, handling
 *                         user selections via [ui.userNotifier.UserNotifier], performing
 *                         audio conversion via [audio.flac.AudioStreamToFlac], and
 *                         executing commands via [data.command.CommandRunner].
 */
interface AudioMerger {

    /**
     * Performs the merge operation using the provided input files.
     *
     * This method orchestrates the process of:
     * 1. Determining which file provides the video stream.
     * 2. Identifying and allowing selection of the desired audio streams from both `file1` and `file2`.
     * 3. Handling any necessary audio conversions for selected streams whose codecs are unsupported for direct merging.
     * 4. Executing the merge command (e.g., FFmpeg) to create a new output file containing the selected video stream
     *    and the selected (and potentially processed/converted) audio streams.
     *
     * The original input files (`file1`, `file2`) are generally not modified.
     * The specific behavior regarding user interaction (for stream selection)
     * and the handling of unsupported codecs depends on the implementation (as seen in [FfprobeAudioMerger]).
     *
     * @param file1 The first media file potentially containing video and/or audio streams.
     * @param file2 The second media file potentially containing video and/or audio streams.
     * @see FfprobeAudioMerger.merge
     * @see ProcessedStreamInfo
     */
    fun merge(
        file1: File,
        file2: File,
    )
}
