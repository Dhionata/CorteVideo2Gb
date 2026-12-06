package download.m3u8

import java.io.File

/**
 * Immutable request describing one or more M3U8 URLs to download without re-encoding.
 *
 * @property urls Ordered list of validated HTTP/HTTPS M3U8 URLs.
 * @property outputDirectory Destination directory where downloaded files will be saved.
 * @property outputFormat Target container format for stream copy.
 * @property customFileName Optional base filename (suffixed with `_1`, `_2`, ... when multiple URLs are provided).
 * @property referer Optional HTTP Referer header sent when fetching playlists and segments.
 * @property userAgent Optional HTTP User-Agent header sent when fetching playlists and segments.
 */
data class M3u8DownloadRequest(
    val urls: List<String>,
    val outputDirectory: File,
    val outputFormat: M3u8OutputFormat = M3u8OutputFormat.MP4,
    val customFileName: String? = null,
    val referer: String? = null,
    val userAgent: String? = null,
)
