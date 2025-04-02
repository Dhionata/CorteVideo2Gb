package ui.progress

interface Progress {
    var userCancelled: Boolean

    fun updateProgress(progress: Double, status: Double)
    fun handleProgressUpdate(line: String, totalDuration: Double)
    fun close()
}
