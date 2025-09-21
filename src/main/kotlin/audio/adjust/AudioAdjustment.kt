package audio.adjust

import data.MediaAnalysisResult

/**
 * Defines a contract for components capable of adjusting the timing (synchronization)
 * of audio streams within a media file.
 *
 * Implementations are responsible for handling the entire adjustment process,
 * which may include:
 * - Identifying available audio streams from the pre-analyzed result.
 * - Interacting with the user to determine which streams to adjust and the desired time offset.
 * - Executing the actual adjustment, potentially using external tools like FFmpeg.
 * - Generating a new output file with the adjusted audio.
 */
interface AudioAdjustment {

    /**
     * Performs an audio timing adjustment based on a pre-existing media analysis.
     *
     * @param analysisResult The comprehensive analysis of the media file, containing all stream info.
     */
    fun adjustAudio(analysisResult: MediaAnalysisResult)
}