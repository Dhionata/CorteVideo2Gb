package video.quality

import java.io.File

/**
 * GPU hardware-accelerated decoding configuration.
 * Configures automatic hardware acceleration with immediate download to system memory in yuv420p format.
 */
class GpuDecoderConfig : DecoderConfig {
    override fun buildInputArgs(videoFile: File): List<String> =
        listOf("-hwaccel", "auto", "-hwaccel_output_format", "yuv420p", "-i", videoFile.path)
}
