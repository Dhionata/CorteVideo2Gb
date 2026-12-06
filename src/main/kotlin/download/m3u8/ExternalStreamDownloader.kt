package download.m3u8

import java.io.File

/**
 * Contract for downloading videos from webpages or streaming manifests via an external extractor
 * (such as `yt-dlp`) using lossless stream copy.
 */
interface ExternalStreamDownloader {
    fun download(
        url: String,
        outputDirectory: File,
        outputFormat: M3u8OutputFormat,
        customBaseName: String? = null,
        referer: String? = null,
        userAgent: String? = null,
    ): File
}
