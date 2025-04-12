package join

import java.io.File

/**
 * Defines a contract for components responsible for concatenating (joining)
 * multiple media files into a single output file.
 *
 * Implementations typically handle the process of combining sequential
 * media segments (often created by a splitting process) back into one file,
 * potentially using external tools like FFmpeg.
 *
 * @see FfmpegJoin An example implementation using FFmpeg's concat demuxer.
 */
interface Join {

    /**
     * Joins the specified list of media files sequentially into a single output file.
     *
     * Implementations like [FfmpegJoin] often create a temporary manifest file
     * listing the input files and then use an external tool (like FFmpeg)
     * to perform the concatenation, typically using stream copying (`-c copy`)
     * to avoid re-encoding if possible.
     *
     * The output filename is usually derived from the input files, and the
     * original input files are not modified.
     *
     * @param files A [List] of [File] objects representing the media segments
     *              to be joined, in the desired order of concatenation.
     * @see FfmpegJoin.joinFiles
     */
    fun joinFiles(files: List<File>)
}
