package video.quality.vmaf

import video.quality.ComparisonStrategy
import java.io.File

class VmafCpuStrategy : ComparisonStrategy {
    override val displayName: String = "VMAF (CPU)"

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val filterConfig = "libvmaf=n_threads=${Runtime.getRuntime().availableProcessors()}:log_path=log_vmaf_cpu.json"
        return listOf(
            "-i", distortedVideo.path,
            "-i", originalVideo.path,
            "-filter_complex", filterConfig
        )
    }

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_libvmaf" in it && "VMAF score:" in it
        }
    }
}
