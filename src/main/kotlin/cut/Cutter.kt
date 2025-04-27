package cut

import java.io.File

/**
 * Defines a contract for components responsible for splitting (cutting) a media file
 * into multiple smaller segments.
 *
 * The primary goal is often to break down large files that exceed a specific size limit
 * (e.g., 2GB) into manageable parts, ensuring each resulting timeCalculator is below that limit.
 *
 * Implementations typically handle:
 * - Potentially converting the input file to a suitable format (like MP4) if necessary.
 * - Determining if the file actually needs splitting based on its size.
 * - Calculating appropriate timeCalculator durations, possibly based on bitrate.
 * - Executing the splitting process, often using external tools like FFmpeg's timeCalculator muxer.
 * - Potentially iterating and adjusting timeCalculator duration if initial cuts produce oversized segments.
 * - Placing the resulting timeCalculator files into a designated output directory.
 *
 * @see FfmpegCutter An example implementation using FFmpeg.
 */
interface Cutter {

    /**
     * Initiates the process of splitting the given media file into smaller segments.
     *
     * If the input file (or a converted version of it) is already below a predefined
     * size threshold, the implementation might choose to do nothing. Otherwise, it
     * proceeds to cut the file into multiple parts, aiming to keep each part under
     * the size limit.
     *
     * The original `selectedFile` is typically not modified. Output segments are
     * usually created in a new directory related to the input file's name.
     *
     * @param selectedFile The input media file to be potentially cut into segments.
     * @see FfmpegCutter.cut
     */
    fun cut(selectedFile: File)
}
