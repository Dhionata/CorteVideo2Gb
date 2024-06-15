package interfaces

import data.CommandRunnerImp
import java.io.File

interface SegmentProcessor {
    fun processSegments(
        mp4File: File,
        parentDir: File,
        segmentTimeSeconds: Double,
        commandRunner: CommandRunner = CommandRunnerImp(),
    )
}
