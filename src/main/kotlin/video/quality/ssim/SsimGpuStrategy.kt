package video.quality.ssim

import java.io.File
import video.quality.ComparisonStrategy

class SsimGpuStrategy : ComparisonStrategy {
    override val displayName: String = "SSIM (GPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val filterComplex = "[0:v][1:v]scale2ref=flags=bicubic[distorted][ref];[distorted][ref]ssim"
        return listOf(
            "-hwaccel", "auto", "-i", distortedVideo.path,
            "-hwaccel", "auto", "-i", originalVideo.path,
            "-filter_complex", filterComplex
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_ssim" in it && "All:" in it
        }
    }
}
