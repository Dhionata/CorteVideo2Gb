package download.m3u8

/**
 * Resolves the `yt-dlp` executable path (downloading and verifying it if necessary).
 */
fun interface YtDlpExecutableProvider {
    fun resolveExecutable(): String
}
