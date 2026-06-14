package video.quality

import java.io.File

/**
 * CPU decoding configuration. Outputs standard arguments.
 */
class CpuDecoderConfig : DecoderConfig {
    override fun buildInputArgs(videoFile: File): List<String> =
        listOf("-i", videoFile.path)
}
