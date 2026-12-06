package download.m3u8

/**
 * Inspects an M3U8 playlist URL to determine optimal stream selection and total VOD duration.
 */
fun interface M3u8PlaylistInspector {
    /**
     * Fetches and inspects [url], returning [M3u8PlaylistMetadata] for FFmpeg execution.
     */
    fun inspect(
        url: String,
        referer: String?,
        userAgent: String?,
    ): M3u8PlaylistMetadata

    fun inspect(url: String): M3u8PlaylistMetadata = inspect(url, null, null)
}
