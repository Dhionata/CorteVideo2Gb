package video.quality.vmaf

import video.quality.BaseQualityStrategy
import video.quality.DecoderConfig

/**
 * Common abstraction for VMAF calculation, encapsulating the filter name and result parsing.
 */
abstract class AbstractVmafStrategy(decoderConfig: DecoderConfig) : BaseQualityStrategy(decoderConfig) {
    override val filterName: String
        get() = "libvmaf=n_threads=${Runtime.getRuntime().availableProcessors()}"

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_libvmaf" in it && "VMAF score:" in it
        }
    }
}
