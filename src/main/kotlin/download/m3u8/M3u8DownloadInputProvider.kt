package download.m3u8

/**
 * Provider responsible for collecting an [M3u8DownloadRequest] from the user.
 */
fun interface M3u8DownloadInputProvider {
    /**
     * Prompts the user for M3U8 URL(s), output format, destination directory, and optional parameters.
     *
     * @throws ui.OperationCancelledException if the user cancels the dialog.
     */
    fun collectDownloadRequest(): M3u8DownloadRequest
}
