package video.quality

import data.command.CommandRunner
import ui.userNotifier.UserNotifier
import java.io.File

/**
 * Defines a contract for components responsible for calculating a video quality
 * comparison metric between two video files. Typically, this involves comparing
 * an original/reference video against a processed/distorted version.
 *
 * Implementations are expected to handle the following logical steps, potentially
 * involving user interaction or external tools:
 * 1.  Receive exactly two video files for comparison.
 * 2.  Determine which file serves as the reference (e.g., based on file size, metadata, or user input).
 *     *Example:* [QualityCalculatorDefault] uses file size, assuming the larger file is the reference.
 * 3.  Allow selection of a comparison algorithm (e.g., VMAF, PSNR, SSIM).
 *     *Example:* [QualityCalculatorDefault] uses a [UserNotifier] to prompt the user for this selection.
 * 4.  Execute an external tool (commonly FFmpeg) with the appropriate filter
 *     (e.g., `libvmaf`, `ssim`, `psnr`) to perform the calculation.
 *     *Example:* [QualityCalculatorDefault] uses a [CommandRunner] to execute FFmpeg.
 * 5.  Parse the output of the external tool to extract the specific line containing the
 *     calculated quality score(s).
 *
 * @see QualityCalculatorDefault An example implementation using [UserNotifier] for method selection
 *                              and [CommandRunner] to execute FFmpeg. It determines the reference
 *                              video based on file size.
 */
interface QualityCalculator {

    /**
     * Calculates a quality comparison metric between two provided video files.
     *
     * This method orchestrates the comparison process based on the implementation's strategy:
     * - It takes exactly two video files as input.
     * - It determines the reference and distorted videos (e.g., [QualityCalculatorDefault] uses file size).
     * - It selects a comparison method (e.g., [QualityCalculatorDefault] prompts the user via [UserNotifier]).
     * - It executes the comparison using an underlying tool (e.g., [QualityCalculatorDefault] uses FFmpeg via [CommandRunner]).
     * - It parses the tool's output and returns the single line containing the relevant quality score(s).
     *
     * @param videoFiles A [List] containing exactly two [File] objects: the reference video
     *                   and the distorted video to compare against it. The implementation
     *                   is responsible for identifying which is which if necessary (e.g.,
     *                   [QualityCalculatorDefault] assumes the larger one is the reference).
     * @return A single [String] line extracted from the comparison tool's output (e.g., FFmpeg's stderr)
     *         that contains the calculated quality metric. Examples:
     *         - `"[Parsed_ssim_0 @ ...] SSIM Y:0.98... U:0.99... V:0.99... All:0.98..."`
     *         - `"[Parsed_psnr_0 @ ...] PSNR y:45. PSNR u:48. PSNR v:49. average:46...."`
     *         - `"[Parsed_libvmaf_0 @ ...] VMAF score: 95.123456"`
     * @throws IllegalArgumentException Implementations like [QualityCalculatorDefault] will throw
     *                                  this if `videoFiles` does not contain exactly two files.
     * @throws Exception May throw other exceptions if the underlying command execution fails
     *                   (e.g., FFmpeg command not found, invalid video file format,
     *                   filter configuration errors, issues during parsing).
     * @see QualityCalculatorDefault.calculateComparison
     */
    fun calculateComparison(videoFiles: List<File>): String
}
