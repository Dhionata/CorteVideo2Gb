package ui.progress

import data.segment.SegmentTimeCalculator

interface Progress {
    var userCancelled: Boolean
    fun updateProgress(progress: Int, status: String)
    fun handleProgressUpdate(
        line: String,
        totalDuration: Double,
        notifier: Progress,
        segmentTimeCalculator: SegmentTimeCalculator,
    )

    fun close()
}
