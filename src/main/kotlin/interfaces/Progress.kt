package interfaces

interface Progress {
    fun updateProgress(progress: Int, status: String)
    fun close()
}
