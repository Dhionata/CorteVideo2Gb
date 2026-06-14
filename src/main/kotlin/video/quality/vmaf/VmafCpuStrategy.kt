package video.quality.vmaf

import video.quality.BaseQualityStrategy
import video.quality.CpuDecoderConfig

/**
 * Implementation of [BaseQualityStrategy] for calculating the VMAF (Video Multimethod Assessment Fusion)
 * score utilizing the CPU via FFmpeg's `libvmaf` filter.
 */
class VmafCpuStrategy : AbstractVmafStrategy(CpuDecoderConfig()) {
    override val displayName: String = "VMAF (CPU)"
}
