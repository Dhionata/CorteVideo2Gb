package video.quality

import java.io.File

/**
 * Interface representing standard and hardware-accelerated decoding configurations for FFmpeg.
 */
interface DecoderConfig {
    /**
     * Builds the input flags and arguments for the specified video file.
     *
     * @param videoFile The media file to be decoded.
     * @return A list of command-line arguments to precede the input file in FFmpeg.
     */
    fun buildInputArgs(videoFile: File): List<String>
}
