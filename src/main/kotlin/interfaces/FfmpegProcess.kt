package interfaces

import java.io.File

// Interface for FFmpeg processing
interface FfmpegProcessor {
    fun processVideo(selectedFile: File, segmentTimeSeconds: Long)
}
