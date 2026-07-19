package video.quality.psnr

import video.quality.GpuDecoderConfig

/**
 * Implementation of [AbstractPsnrStrategy] for calculating the PSNR (Peak Signal-to-Noise Ratio)
 * utilizing GPU hardware acceleration via FFmpeg.
 */
class PsnrGpuStrategy : AbstractPsnrStrategy(GpuDecoderConfig()) {
    override val displayName: String = "PSNR (GPU)"
}
