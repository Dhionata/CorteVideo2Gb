package join

import data.MediaAnalysisResult

/**
 * Defines a contract for components responsible for concatenating (joining)
 * multiple media files into a single output file.
 */
interface Join {

    /**
     * Joins the specified list of media files sequentially into a single output file.
     *
     * @param analysisResults A [List] of [MediaAnalysisResult] objects representing the files
     *                        to be joined, in the desired order of concatenation.
     */
    fun joinFiles(analysisResults: List<MediaAnalysisResult>)
}
