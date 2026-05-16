package video.quality

import data.command.CommandRunner
import java.io.File
import ui.userNotifier.UserNotifier
import video.quality.psnr.PsnrGpuStrategy
import video.quality.psnr.PsnrStrategy
import video.quality.ssim.SsimGpuStrategy
import video.quality.ssim.SsimStrategy
import video.quality.vmaf.VmafCpuStrategy
import video.quality.vmaf.VmafGpuStrategy

/**
 * Defines a contract for components responsible for calculating a video quality
 * comparison metric between two video files. This typically involves comparing
 * an original (reference) video against a processed (distorted) version.
 *
 * Implementations, such as [QualityCalculatorDefault], are expected to:
 * 1.  Operate on two video files: an original (reference) and a distorted version.
 *     The `calculateComparison` method in this interface explicitly accepts these
 *     as `originalVideo` and `distortedVideo` parameters.
 * 2.  Select a comparison algorithm (e.g., VMAF, PSNR, SSIM). This selection
 *     can be based on a provided strategy, user input, or a default.
 *     [QualityCalculatorDefault], for instance, uses the `comparisonStrategy` passed to its
 *     `calculateComparison` method. If this parameter is `null`, it prompts the user
 *     (via [UserNotifier]) to choose from its `availableStrategies` (which, by default,
 *     include VMAF CPU/GPU, SSIM CPU/GPU, and PSNR CPU/GPU variants).
 * 3.  Construct and execute a command for an external tool (commonly FFmpeg)
 *     using the selected algorithm's specific filters (e.g., `libvmaf`, `ssim`, `psnr`).
 *     [QualityCalculatorDefault] uses a [CommandRunner] to build and execute these FFmpeg commands.
 * 4.  Parse the output from the external tool to extract the relevant quality score(s).
 *     [QualityCalculatorDefault] relies on the chosen [ComparisonStrategy] to parse the result.
 *
 * @see QualityCalculatorDefault A default implementation that:
 *                              - Accepts `originalVideo` and `distortedVideo` directly in its `calculateComparison` method.
 *                              - For strategy selection:
 *                                  - Uses a `ComparisonStrategy` if one is explicitly passed to its `calculateComparison` method.
 *                                  - If no strategy is passed (`null`), it prompts the user to select from its `availableStrategies`
 *                                    (VMAF CPU/GPU, SSIM CPU/GPU, PSNR CPU/GPU variants by default) via a [UserNotifier].
 *                              - Employs a [CommandRunner] for executing FFmpeg commands.
 *                              - Relies on the chosen `ComparisonStrategy` for parsing FFmpeg's output.
 */
interface QualityCalculator {
    /**
     * A list of all quality comparison strategies supported by this calculator.
     */
    val availableStrategies: List<ComparisonStrategy>
        get() = listOf(
            VmafCpuStrategy(), VmafGpuStrategy(), SsimStrategy(), SsimGpuStrategy(), PsnrStrategy(), PsnrGpuStrategy(),
            FastSampleStrategy(VmafCpuStrategy()), FastSampleStrategy(SsimStrategy()), FastSampleStrategy(PsnrStrategy())
        )

    /**
     * Calculates a quality comparison metric between a given original (reference) video and a distorted video.
     *
     * This method orchestrates the comparison process. Based on [QualityCalculatorDefault]'s approach,
     * this typically involves:
     * - Determining the [ComparisonStrategy] to use:
     *   [QualityCalculatorDefault] will use the `comparisonStrategy` parameter if it's provided (not `null`).
     *   If `comparisonStrategy` is `null`, [QualityCalculatorDefault] then prompts the user (via [UserNotifier])
     *   to select from its `availableStrategies` (defaulting to VMAF CPU/GPU, SSIM CPU/GPU, PSNR CPU/GPU variants).
     * - Building and executing an FFmpeg command (via [CommandRunner] in [QualityCalculatorDefault])
     *   based on the chosen strategy, the `originalVideo`, and the `distortedVideo`.
     * - Parsing the command's output using the chosen strategy's parsing logic to extract the quality metric.
     *
     * @param originalVideo The reference [File] object for the original video.
     * @param distortedVideo The [File] object for the distorted video to be compared against the original.
     * @param comparisonStrategy An optional [ComparisonStrategy] to be used for the calculation.
     *                           If a strategy is provided (not `null`), [QualityCalculatorDefault] will use it.
     *                           If `null`, [QualityCalculatorDefault] will prompt the user to select a strategy
     *                           from its `availableStrategies` (e.g., VMAF CPU/GPU, SSIM CPU/GPU,
     *                           PSNR CPU/GPU by default) using a [UserNotifier].
     * @return A single [String] line extracted from the comparison tool's output (e.g., FFmpeg's stderr)
     *         containing the calculated quality metric. If parsing fails, [QualityCalculatorDefault]
     *         returns a message like `"Could not parse comparison result for [Strategy Name] from FFmpeg output."`.
     *         Examples of successful output:
     *         - `"[Parsed_ssim_0 @ ...] SSIM Y:0.98... U:0.99... V:0.99... All:0.98..."`
     *         - `"[Parsed_psnr_0 @ ...] PSNR y:45. PSNR u:48. PSNR v:49. average:46...."`
     *         - `"[Parsed_libvmaf_0 @ ...] VMAF score: 95.123456"`
     * @throws Exception May throw exceptions related to command execution failures
     *                   (e.g., FFmpeg command not found, invalid video file format,
     *                   filter configuration errors), issues during strategy selection (e.g., if user interaction fails),
     *                   or problems during the parsing of the tool's output if the strategy's parser encounters an unrecoverable error.
     * @see QualityCalculatorDefault.calculateComparison for a specific implementation which
     *      takes `originalVideo` and `distortedVideo` directly, uses a provided `ComparisonStrategy`
     *      or prompts the user for one if `null` (using [UserNotifier] and `availableStrategies`),
     *      and utilizes FFmpeg (via [CommandRunner]) for the comparison.
     */
    fun calculateComparison(originalVideo: File, distortedVideo: File, comparisonStrategy: ComparisonStrategy? = null): String
}
