package interfaces

import java.io.File

interface SegmentProcessor {
    fun processSegments(mp4File: File, parentDir: File, fileName: String, segmentTimeSeconds: Double)
}
