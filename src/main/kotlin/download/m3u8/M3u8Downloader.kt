package download.m3u8

import java.io.File

/**
 * Contract for downloading M3U8 (HLS) streams locally without re-encoding.
 */
interface M3u8Downloader {
    /**
     * Downloads all M3U8 URLs specified in [request] without re-encoding and returns the created output files.
     */
    fun download(request: M3u8DownloadRequest): List<File>
}
