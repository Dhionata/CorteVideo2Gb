package video.quality.psnr

import video.quality.BaseQualityStrategy
import video.quality.CpuDecoderConfig

/**
 * Implementation of [BaseQualityStrategy] for calculating the PSNR (Peak Signal-to-Noise Ratio)
 * utilizing the CPU via FFmpeg.
 */
class PsnrStrategy : AbstractPsnrStrategy(CpuDecoderConfig()) {
    override val displayName: String = "PSNR (CPU)"
}
