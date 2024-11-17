package ui.progress

interface Progress {
    var userCancelled: Boolean
    fun updateProgress(progress: Int, status: String)
    fun close()
}
