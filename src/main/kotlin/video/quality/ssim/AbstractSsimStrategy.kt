package video.quality.ssim

import video.quality.BaseQualityStrategy
import video.quality.DecoderConfig

/**
 * Common abstraction for SSIM calculation, encapsulating the filter name and result parsing.
 */
abstract class AbstractSsimStrategy(decoderConfig: DecoderConfig) : BaseQualityStrategy(decoderConfig) {
    override val filterName: String = "ssim"

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_ssim" in it && "All:" in it
        }
    }
}
