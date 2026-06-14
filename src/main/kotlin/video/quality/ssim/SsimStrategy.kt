package video.quality.ssim

import video.quality.BaseQualityStrategy
import video.quality.CpuDecoderConfig

/**
 * Implementation of [BaseQualityStrategy] for calculating the SSIM (Structural Similarity Index Measure)
 * utilizing the CPU via FFmpeg.
 */
class SsimStrategy : AbstractSsimStrategy(CpuDecoderConfig()) {
    override val displayName: String = "SSIM (CPU)"
}
