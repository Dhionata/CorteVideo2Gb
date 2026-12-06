package download.m3u8

import java.io.File

/**
 * Contract for downloading a numbered media segment sequence (`init` + `seg-1..N`) and remuxing it losslessly.
 */
interface SegmentSequenceDownloader {
    fun downloadSequence(
        template: SegmentSequenceTemplate,
        outputFile: File,
        outputFormat: M3u8OutputFormat,
        referer: String? = null,
        userAgent: String? = null,
    ): File
}
