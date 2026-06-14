package video.quality.vmaf

import video.quality.GpuDecoderConfig

/**
 * Implementation of [BaseQualityStrategy] for calculating the VMAF (Video Multimethod Assessment Fusion)
 * score utilizing GPU hardware acceleration via FFmpeg's `libvmaf` filter.
 */
class VmafGpuStrategy : AbstractVmafStrategy(GpuDecoderConfig()) {
    override val displayName: String = "VMAF (GPU)"
}
