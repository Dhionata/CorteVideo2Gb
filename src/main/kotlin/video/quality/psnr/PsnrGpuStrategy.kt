package video.quality.psnr

import video.quality.ComparisonStrategy
import java.io.File

class PsnrGpuStrategy : ComparisonStrategy {
    override val displayName: String = "PSNR (GPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        return listOf(
            "-hwaccel", "auto", "-i", distortedVideo.path, "-hwaccel", "auto", "-i", originalVideo.path, "-filter_complex", "psnr"
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_psnr" in it && "average:" in it
        }
    }
}
