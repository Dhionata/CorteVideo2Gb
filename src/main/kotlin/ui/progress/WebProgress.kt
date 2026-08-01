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
    private val timeCalculator: TimeCalculator,
) : Progress {
    companion object {
        private val logger = LoggerFactory.getLogger(WebProgress::class.java)
    }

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
        val result = processLine(line)
        if (result != null) {
            val (currentTime, speed) = result
            if (totalDuration > 0) {
                val progressValue = (currentTime / totalDuration * 100).coerceIn(0.0, 100.0)
                val estimatedTimeRemaining =
                    ((totalDuration - currentTime).coerceAtLeast(0.0) / speed)
                        .takeIf { it.isFinite() }
                        ?.coerceAtLeast(0.0)
                        ?: 0.0
                updateProgress(progressValue, estimatedTimeRemaining)
            }
        } else if (totalFrames != null && totalFrames > 0) {
            val frameRegex = """frame=\s*(\d+)""".toRegex()
            val frameMatch = frameRegex.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull()

            if (frameMatch != null) {
                val progressValue = (frameMatch.toDouble() / totalFrames * 100).coerceIn(0.0, 100.0)
                updateProgress(progressValue, 0.0)
            }
        }
    }

    private fun processLine(line: String): Pair<Double, Double>? {
        val timeRegex = """time=\s*([\d:.]+)""".toRegex()
        val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

        val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
        val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

        if (timeMatch != null) {
            val currentTime = runCatching { timeCalculator.parseTimeToSeconds(timeMatch) }
                .getOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 }
                ?: return null
            val speed = speedMatch?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it > 0.0 }
                ?: 1.0
            return Pair(currentTime, speed)
        }
        return null
    }

    override fun close() {
        logger.info("WebProgress closed.")
        WebProgressState.active = false
        WebProgressState.progress = 0.0
        WebProgressState.estimatedTimeRemaining = 0.0
        WebProgressState.currentProcess = null
    }
}
