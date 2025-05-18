package video.quality.ssim

import video.quality.ComparisonStrategy
import java.io.File

class SsimGpuStrategy : ComparisonStrategy {
    override val displayName: String = "SSIM (GPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        return listOf(
            "-hwaccel", "auto", "-i", distortedVideo.path, "-hwaccel", "auto", "-i", originalVideo.path, "-filter_complex", "ssim"
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_ssim" in it && "All:" in it
        }
    }
}
