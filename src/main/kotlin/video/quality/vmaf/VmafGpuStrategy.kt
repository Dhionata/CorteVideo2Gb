package video.quality.vmaf

import video.quality.ComparisonStrategy
import java.io.File

class VmafGpuStrategy : ComparisonStrategy {
    override val displayName: String = "VMAF (GPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val filterConfig = "libvmaf=n_threads=${Runtime.getRuntime().availableProcessors()}:log_path=log_vmaf_gpu.json"
        return listOf(
            "-hwaccel", "auto", "-i", distortedVideo.path,
            "-hwaccel", "auto", "-i", originalVideo.path,
            "-filter_complex", filterConfig
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_libvmaf" in it && "VMAF score:" in it
        }
    }
}
