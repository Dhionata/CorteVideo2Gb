package video.quality

/**
 * Defines a contract for components responsible for calculating a video quality
 * comparison metric between two video files (typically an original/reference
 * video and a processed/distorted version).
 *
 * Implementations are expected to:
 * 1.  Guide the user to select exactly two video files for comparison.
 * 2.  Potentially determine which file serves as the reference (e.g., based on size or user input).
 * 3.  Allow the user to choose a specific comparison algorithm (e.g., VMAF, PSNR, SSIM).
 * 4.  Execute an external tool (like FFmpeg with appropriate filters like `libvmaf`, `ssim`, `psnr`)
 *     to perform the comparison calculation.
 * 5.  Parse the output of the external tool to extract the relevant result line containing the score.
 *
 * @see QualityCalculatorDefault An example implementation using [ui.fileSelector.VideoFileSelector]
 *                              for file selection, [ui.userNotifier.UserNotifier] for method selection,
 *                              and [data.command.CommandRunner] to execute FFmpeg.
 */
interface QualityCalculator {

    /**
     * Initiates the video quality comparison process.
     *
     * This method orchestrates the workflow:
     * - Prompts the user to select two video files.
     * - Prompts the user to select a comparison method (e.g., "libvmaf", "ssim", "psnr").
     * - Executes the comparison using an underlying tool (like FFmpeg).
     * - Parses and returns the specific line from the tool's output that contains the calculated
     *   quality score(s).
     *
     * @return A [String] representing the raw output line from the comparison tool
     *         (e.g., FFmpeg's filter output) that contains the calculated quality metric
     *         (e.g., "VMAF score: 95.123" or frame-level PSNR/SSIM values).
     * @throws IllegalArgumentException Implementations like [QualityCalculatorDefault] may throw
     *                                  this if the user does not select exactly two files.
     * @throws Exception Other exceptions may occur if the underlying command execution fails
     *                   (e.g., FFmpeg not found, invalid files, filter errors).
     * @see QualityCalculatorDefault.calculateComparison
     */
    fun calculateComparison(): String
}
