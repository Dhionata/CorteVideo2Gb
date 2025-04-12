package audio.adjust

import java.io.File

/**
 * Defines a contract for components capable of adjusting the timing (synchronization)
 * of audio streams within a media file.
 *
 * Implementations are responsible for handling the entire adjustment process,
 * which may include:
 * - Identifying available audio streams in the input file.
 * - Interacting with the user to determine which streams to adjust and the desired time offset
 *   (e.g., using data structures like [AudioAdjustmentData]).
 * - Executing the actual adjustment, potentially using external tools or libraries
 *   (like the implementation in [FfmpegAudioAdjustment]).
 * - Typically, generating a new output file with the adjusted audio, leaving the original file untouched.
 */
interface AudioAdjustment {

    /**
     * Performs an audio timing adjustment on the specified media file.
     *
     * The specific streams to adjust and the amount/direction of adjustment
     * are typically determined by the implementation, often through user interaction.
     *
     * @param file The input media file containing the audio streams to potentially adjust.
     *             Implementations should not modify this file directly but rather create
     *             a new output file with the adjustments.
     * @see FfmpegAudioAdjustment An example implementation using ffmpeg.
     * @see AudioAdjustmentData A data class often used to hold adjustment parameters obtained from the user.
     */
    fun adjustAudio(file: File)
}
