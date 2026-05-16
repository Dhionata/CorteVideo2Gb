package video.quality.psnr

import java.io.File
import video.quality.ComparisonStrategy

/**
 * Implementation of [ComparisonStrategy] for calculating the PSNR (Peak Signal-to-Noise Ratio)
 * utilizing the CPU via FFmpeg.
 */
class PsnrStrategy : ComparisonStrategy {
    override val displayName: String = "PSNR (CPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val filterComplex = "[0:v][1:v]scale2ref=flags=bicubic[distorted][ref];[distorted][ref]psnr"
        return listOf(
            "-i", distortedVideo.path,
            "-i", originalVideo.path,
            "-filter_complex", filterComplex
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_psnr" in it && "average:" in it
        }
    }
}
