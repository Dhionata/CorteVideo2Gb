package video.quality

import java.io.File

interface ComparisonStrategy {
    val displayName: String
    fun buildFfmpegFilterArgs(originalVideo: File, distortedVideo: File): List<String>
    fun parseResult(ffmpegOutput: String): String?
}
