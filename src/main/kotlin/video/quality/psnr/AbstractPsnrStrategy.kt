package video.quality.psnr

import video.quality.BaseQualityStrategy
import video.quality.DecoderConfig

/**
 * Common abstraction for PSNR calculation, encapsulating the filter name and result parsing.
 */
abstract class AbstractPsnrStrategy(decoderConfig: DecoderConfig) : BaseQualityStrategy(decoderConfig) {
    override val filterName: String = "psnr"

    override fun parseResult(ffmpegOutput: String): String? {
        return ffmpegOutput.split('\n').firstOrNull {
            "[Parsed_psnr" in it && "average:" in it
        }
    }
}
