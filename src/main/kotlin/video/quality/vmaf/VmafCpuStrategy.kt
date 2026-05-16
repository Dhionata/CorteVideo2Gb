package video.quality.vmaf

import java.io.File
import video.quality.ComparisonStrategy

/**
 * Implementation of [ComparisonStrategy] for calculating the VMAF (Video Multimethod Assessment Fusion)
 * score utilizing the CPU via FFmpeg's `libvmaf` filter.
 */
class VmafCpuStrategy : ComparisonStrategy {
    override val displayName: String = "VMAF (CPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val vmafConfig = "libvmaf=n_threads=${Runtime.getRuntime().availableProcessors()}"
        val filterComplex = "[0:v][1:v]scale2ref=flags=bicubic[distorted][ref];[distorted][ref]$vmafConfig"
        return listOf(
            "-i", distortedVideo.path,
            "-i", originalVideo.path,
            "-filter_complex", filterComplex
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_libvmaf" in it && "VMAF score:" in it
        }
    }
}
