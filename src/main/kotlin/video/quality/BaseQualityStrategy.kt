package video.quality

import java.io.File

/**
 * Base abstract class for video quality comparison strategies.
 * Encapsulates the common FFmpeg argument building logic and scale2ref filter setup
 * to follow the DRY (Don't Repeat Yourself) principle.
 *
 * @property decoderConfig The decoding configuration strategy to use.
 */
abstract class BaseQualityStrategy(private val decoderConfig: DecoderConfig) : ComparisonStrategy {

    /**
     * The specific filter name and configuration for the quality metric (e.g., "ssim", "psnr", "libvmaf").
     */
    abstract val filterName: String

    override fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String> {
        val filterComplex = "[0:v][1:v]scale2ref=flags=bicubic[distorted][ref];[distorted][ref]$filterName"
        return decoderConfig.buildInputArgs(distortedVideo) +
                decoderConfig.buildInputArgs(originalVideo) +
                listOf("-filter_complex", filterComplex)
    }
}
