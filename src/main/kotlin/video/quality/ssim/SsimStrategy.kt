package video.quality.ssim

import java.io.File
import video.quality.ComparisonStrategy

class SsimStrategy : ComparisonStrategy {
    override val displayName: String = "SSIM (CPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        return listOf(
            "-i", distortedVideo.path, "-i", originalVideo.path, "-filter_complex", "ssim"
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_ssim" in it && "All:" in it
        }
    }
}
