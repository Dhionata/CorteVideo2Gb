package video.subtitle

import data.MediaAnalysisResult
import java.io.File

/**
 * Defines a contract for components responsible for adding permanent ("hardcoded")
 * subtitles to a video file.
 */
interface VideoSubtitle {

    /**
     * Creates a new video file by permanently rendering the contents of `subtitleFile`
     * onto the video frames of the media file described by `analysisResult`.
     *
     * @param analysisResult The pre-computed analysis of the source video file.
     * @param subtitleFile The subtitle [File] (e.g., SRT, ASS format) to be hardcoded.
     */
    fun hardSubtitles(analysisResult: MediaAnalysisResult, subtitleFile: File)
}
