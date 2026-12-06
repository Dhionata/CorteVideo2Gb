package ui.progress

import data.timeCalculator.TimeCalculator
import org.slf4j.LoggerFactory
import ui.userNotifier.WebProgressState

/**
 * Implementation of [Progress] interface for the Web-based UI.
 *
 * It parses command execution output (FFmpeg-style) and updates the global
 * [WebProgressState] which is polled by the Web frontend.
 */
class WebProgress(
    timeCalculator: TimeCalculator,
) : Progress {
    companion object {
        private val logger = LoggerFactory.getLogger(WebProgress::class.java)
    }

    private val lineParser = ProgressLineParser(timeCalculator)

    override var process: Process?
        get() = WebProgressState.currentProcess
        set(value) {
            WebProgressState.currentProcess = value
        }

    override val wasCancelled: Boolean
        get() = WebProgressState.wasCancelled

    override fun updateProgress(progress: Double, estimatedTimeRemaining: Double) {
        val safeProgress = progress.takeIf { it.isFinite() }?.coerceIn(0.0, 100.0) ?: 0.0
        val safeRemaining = estimatedTimeRemaining.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
        logger.info("WebProgress - Progress: $safeProgress%, Remaining: ${safeRemaining}s")
        WebProgressState.progress = safeProgress
        WebProgressState.estimatedTimeRemaining = safeRemaining
        WebProgressState.active = true
    }

    override fun handleProgressUpdate(line: String, totalDuration: Double, totalFrames: Long?) {
        val parsed = lineParser.parse(line, totalDuration, totalFrames) ?: return
        updateProgress(parsed.progressPercent, parsed.estimatedSecondsRemaining)
    }

    override fun close() {
        logger.info("WebProgress closed.")
        WebProgressState.active = false
        WebProgressState.progress = 0.0
        WebProgressState.estimatedTimeRemaining = 0.0
        WebProgressState.currentProcess = null
    }
}
