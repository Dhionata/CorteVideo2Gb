package download.m3u8

/**
 * Result of fetching an HTTP URL during M3U8 playlist inspection.
 */
internal data class M3u8HttpFetchResult(
    val statusCode: Int,
    val finalUri: String,
    val body: String?,
)
