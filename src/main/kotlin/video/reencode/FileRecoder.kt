package video.reencode

import data.MediaAnalysisResult
import java.io.File

/**
 * Defines a contract for components responsible for re-encoding a media file.
 */
interface FileRecoder {

    /**
     * Re-encodes the media file described by the analysisResult.
     *
     * @param analysisResult The pre-computed analysis of the source file.
     * @param desiredSizeInGB Optional target size for the output file in Gigabytes.
     * @return A [File] object representing the newly created, re-encoded output file.
     */
    fun recodeFile(analysisResult: MediaAnalysisResult, desiredSizeInGB: Double? = null): File
}
