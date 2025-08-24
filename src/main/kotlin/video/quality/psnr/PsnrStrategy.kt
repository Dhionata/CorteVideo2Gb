package video.quality.psnr

import java.io.File
import video.quality.ComparisonStrategy

class PsnrStrategy : ComparisonStrategy {
    override val displayName: String = "PSNR (CPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        return listOf(
            "-i", distortedVideo.path, "-i", originalVideo.path, "-filter_complex", "psnr"
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_psnr" in it && "average:" in it
        }
    }
}
