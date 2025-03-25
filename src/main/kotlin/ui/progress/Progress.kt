package ui.progress

import data.segment.TimeCalculator

interface Progress {
    var userCancelled: Boolean
    fun updateProgress(progress: Double, status: Double)
    fun handleProgressUpdate(
        line: String,
        totalDuration: Double,
        notifier: Progress,
        timeCalculator: TimeCalculator,
    )

    fun close()
}
