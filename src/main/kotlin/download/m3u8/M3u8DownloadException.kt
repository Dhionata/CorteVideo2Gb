package download.m3u8

/**
 * Domain exception thrown when an M3U8 URL cannot be downloaded due to an identifiable
 * playlist, segment, content-type, or HTTP failure.
 */
class M3u8DownloadException(
    val failure: M3u8InspectionFailure,
    val url: String,
    val httpStatusCode: Int? = null,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
