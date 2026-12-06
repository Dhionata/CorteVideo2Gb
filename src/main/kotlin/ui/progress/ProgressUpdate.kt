package ui.progress

/**
 * Parsed progress snapshot extracted from an external command output line.
 *
 * @property progressPercent Completion percentage clamped to `[0.0, 100.0]`.
 * @property estimatedSecondsRemaining Estimated remaining time in seconds (`0.0` when unknown).
 */
data class ProgressUpdate(
    val progressPercent: Double,
    val estimatedSecondsRemaining: Double,
)
