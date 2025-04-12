package video.subtitle

import java.io.File

/**
 * Defines a contract for components responsible for adding permanent ("hardcoded")
 * subtitles to a video file.
 *
 * Implementations are expected to:
 * 1.  Take a source video file and a subtitle file (e.g., .srt, .ass) as input.
 * 2.  Re-encode the video stream, using a video filter (like FFmpeg's `subtitles` or `ass`)
 *     to render the subtitle text directly onto the video frames.
 * 3.  Allow the user to select the video codec for the re-encoding process.
 * 4.  Handle the audio streams from the original video file:
 *     a. Copy compatible audio streams without re-encoding (`-c:a copy`).
 *     b. Potentially convert incompatible audio streams to a suitable format (e.g., FLAC,
 *        as seen in [FfmpegVideoSubtitle]).
 * 5.  Copy metadata from the original video file to the output (`-map_metadata 0`).
 * 6.  Ensure that the original subtitle stream is *not* included as a separate track
 *     in the output file (`-sn`), as it's now part of the video itself.
 * 7.  Generate a new video file (typically MP4) containing the video with embedded subtitles and
 *     the processed audio streams.
 * 8.  Handle file paths, potentially copying the subtitle file temporarily if it's not
 *     in the same directory as the video file.
 *
 * @see FfmpegVideoSubtitle An example implementation using FFmpeg. It utilizes:
 *                          - [ui.userNotifier.UserNotifier] for codec selection.
 *                          - [video.codecs.CodecsProvider] to list available codecs.
 *                          - [data.streams.Streams] implementations to analyze audio streams for compatibility.
 *                          - [data.command.CommandRunner] to execute the FFmpeg command.
 *                          - [data.fileUtilities.FileUtilities] for output filename generation
 *                            and temporary subtitle file handling.
 */
interface VideoSubtitle {

    /**
     * Creates a new video file by permanently rendering the contents of `subtitleFile`
     * onto the video frames of `videoFile`.
     *
     * This process involves re-encoding the video stream using a user-selected codec.
     * Audio streams from the original `videoFile` are typically copied if compatible,
     * or converted if necessary (e.g., to FLAC). Metadata is usually preserved.
     *
     * The original `videoFile` and `subtitleFile` are not modified. A new file
     * (e.g., `videoFileName_with_subs.mp4`) is created in the same directory
     * as the `videoFile`.
     *
     * @param videoFile The source video [File].
     * @param subtitleFile The subtitle [File] (e.g., SRT, ASS format) to be hardcoded
     *                     onto the video. Implementations need to handle the specific
     *                     filter required based on the subtitle format (e.g., `subtitles=` for SRT,
     *                     `ass=` for ASS).
     * @see FfmpegVideoSubtitle.hardSubtitles Where the specific FFmpeg command is
     *                                        constructed and executed, including codec options,
     *                                        audio handling, and filter selection.
     */
    fun hardSubtitles(videoFile: File, subtitleFile: File)
}
