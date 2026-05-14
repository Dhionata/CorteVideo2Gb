package ui.progress

/**
 * Defines a contract for components responsible for displaying and managing
 * the progress of a potentially long-running operation, often associated
 * with an external command-line [Process].
 *
 * Implementations typically provide a visual representation of progress
 * (e.g., a progress bar), parse output from the process to update the
 * progress status and estimate remaining time, and handle cleanup or
 * cancellation.
 *
 * @see ProgressDefault An example implementation using Swing to display
 *                      progress based on parsing FFmpeg-like output.
 */
interface Progress {

    /**
     * Holds a reference to the external [Process] being monitored.
     * This allows implementations to interact with the process, for example,
     * to terminate it if the user cancels the operation or when the
     * operation completes.
     */
    var process: Process?

    val wasCancelled: Boolean
        get() = false

    /**
     * Updates the visual progress indicator based on calculated values.
     *
     * Implementations should use these values to update UI elements like
     * progress bars and status labels.
     *
     * @param progress The current progress, typically represented as a
     *                 percentage value (e.g., 85.5 for 85.5%).
     * @param estimatedTimeRemaining The estimated time remaining for the operation
     *                               to complete, usually in seconds.
     *                               *(Note: The parameter name `status` in the interface
     *                               signature is used as `estimatedTimeRemaining`
     *                               in the `ProgressDefault` implementation).*
     * @see ProgressDefault.updateProgress Where this is implemented using Swing.
     */
    fun updateProgress(progress: Double, estimatedTimeRemaining: Double) // Adjusted param name in KDoc for clarity based on impl.

    /**
     * Processes a single line of output from the monitored process to extract
     * progress information and update the status.
     *
     * Implementations are expected to parse the `line` (often containing
     * specific patterns like FFmpeg's `time=` and `speed=`) to determine
     * the current state of the operation. Using the `totalDuration`, they
     * can calculate the percentage progress and estimated remaining time,
     * typically then calling [updateProgress] with these values.
     *
     * @param line A single line of text output from the standard output or
     *             standard error stream of the monitored [process].
     * @param totalDuration The total duration of the task being monitored
     *                      (e.g., the length of the video being processed in seconds),
     *                      used as a basis for calculating percentage progress.
     * @param totalFrames The total number of frames of the task being monitored,
     *                    used as a fallback for calculating percentage progress if time is unavailable.
     * @see ProgressDefault.handleProgressUpdate Where this parses FFmpeg output.
     * @see updateProgress Which is typically called by this method.
     */
    fun handleProgressUpdate(line: String, totalDuration: Double, totalFrames: Long? = null)

    /**
     * Cleans up resources associated with the progress display when the
     * operation is finished or aborted programmatically.
     *
     * Implementations should dispose of any UI elements (like windows)
     * and potentially terminate the associated [process] if it's still running.
     * This is distinct from user-initiated cancellation (like closing a window),
     * which might be handled separately (as seen in `ProgressDefault`'s
     * window listener).
     *
     * @see ProgressDefault.close
     */
    fun close()
}
