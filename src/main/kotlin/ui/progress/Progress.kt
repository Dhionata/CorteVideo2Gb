package ui.progress

interface Progress {
    var process: Process?

    fun updateProgress(progress: Double, status: Double)
    fun handleProgressUpdate(line: String, totalDuration: Double)
    fun close()
}
