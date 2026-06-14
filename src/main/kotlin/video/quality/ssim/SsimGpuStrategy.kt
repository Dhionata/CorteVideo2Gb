package video.quality.ssim

import video.quality.GpuDecoderConfig

/**
 * Implementation of [BaseQualityStrategy] for calculating the SSIM (Structural Similarity Index Measure)
 * utilizing GPU hardware acceleration via FFmpeg.
 */
class SsimGpuStrategy : AbstractSsimStrategy(GpuDecoderConfig()) {
    override val displayName: String = "SSIM (GPU)"
}
