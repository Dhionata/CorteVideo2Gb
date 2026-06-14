package video.quality.ssim

import java.io.File
import video.quality.ComparisonStrategy

/**
 * Implementation of [ComparisonStrategy] for calculating the SSIM (Structural Similarity Index Measure)
 * utilizing GPU hardware acceleration via FFmpeg.
 */
class SsimGpuStrategy : ComparisonStrategy {
    override val displayName: String = "SSIM (GPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val filterComplex = "[0:v][1:v]scale2ref=flags=bicubic[distorted][ref];[distorted][ref]ssim"
        return listOf(
            "-hwaccel", "auto", "-hwaccel_output_format", "yuv420p", "-i", distortedVideo.path,
            "-hwaccel", "auto", "-hwaccel_output_format", "yuv420p", "-i", originalVideo.path,
            "-filter_complex", filterComplex
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_ssim" in it && "All:" in it
        }
    }
}
