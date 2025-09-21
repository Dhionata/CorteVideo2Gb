package merge

import data.MediaAnalysisResult

/**
 * Defines a contract for components responsible for merging media content,
 * specifically combining audio streams from two source files with the video
 * stream from one of those files into a single output file.
 */
interface AudioMerger {

    /**
     * Performs the merge operation using pre-analyzed information from two media files.
     *
     * @param analysis1 The analysis result for the first media file.
     * @param analysis2 The analysis result for the second media file.
     */
    fun merge(
        analysis1: MediaAnalysisResult,
        analysis2: MediaAnalysisResult,
    )
}
