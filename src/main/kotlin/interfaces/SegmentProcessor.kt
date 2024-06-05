package interfaces

import ffmpeg.FfmpegCommandRunnerImp
import java.io.File

interface SegmentProcessor {
    fun processSegments(
        mp4File: File,
        parentDir: File,
        segmentTimeSeconds: Double,
        commandRunner: FfmpegCommandRunner = FfmpegCommandRunnerImp(),
    )
}
