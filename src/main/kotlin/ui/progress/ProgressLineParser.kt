package ui.progress

import data.timeCalculator.TimeCalculator

/**
 * Shared parser for command progress output lines from FFmpeg (`time=`/`speed=` or `frame=`)
 * and `yt-dlp` (`[download] XX.X% ... ETA HH:MM:SS`).
 */
class ProgressLineParser(
    private val timeCalculator: TimeCalculator,
) {
    companion object {
        private val timeRegex = Regex("""time=\s*([\d:.]+)""")
        private val speedRegex = Regex("""speed=\s*([\d.]+)\s*x""")
        private val frameRegex = Regex("""frame=\s*(\d+)""")
        private val ytDlpProgressRegex = Regex("""\[download\]\s+(\d+(?:\.\d+)?)%(?:.*?ETA\s+([\d:]+))?""")
    }

    /**
     * Parses a single process output [line] into a [ProgressUpdate], or returns `null` if the line
     * does not contain recognized progress information.
     */
    fun parse(line: String, totalDuration: Double, totalFrames: Long? = null): ProgressUpdate? {
        val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
        if (timeMatch != null && totalDuration > 0.0) {
            val currentTime = runCatching { timeCalculator.parseTimeToSeconds(timeMatch) }
                .getOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 }
            if (currentTime != null) {
                val speed = speedRegex.find(line)?.groupValues?.getOrNull(1)
                    ?.toDoubleOrNull()
                    ?.takeIf { it.isFinite() && it > 0.0 }
                    ?: 1.0
                val progressValue = (currentTime / totalDuration * 100.0).coerceIn(0.0, 100.0)
                val remaining = ((totalDuration - currentTime).coerceAtLeast(0.0) / speed)
                    .takeIf { it.isFinite() }
                    ?.coerceAtLeast(0.0)
                    ?: 0.0
                return ProgressUpdate(progressValue, remaining)
            }
        }

        val ytDlpMatch = ytDlpProgressRegex.find(line)
        if (ytDlpMatch != null) {
            val percent = ytDlpMatch.groupValues.getOrNull(1)?.toDoubleOrNull()
            if (percent != null && percent.isFinite()) {
                val etaRaw = ytDlpMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
                val etaSeconds = etaRaw?.let { raw ->
                    runCatching { timeCalculator.parseTimeToSeconds(raw) }
                        .getOrNull()
                        ?.takeIf { it.isFinite() && it >= 0.0 }
                } ?: 0.0
                return ProgressUpdate(percent.coerceIn(0.0, 100.0), etaSeconds)
            }
        }

        if (totalFrames != null && totalFrames > 0L) {
            val frameMatch = frameRegex.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (frameMatch != null) {
                val progressValue = (frameMatch.toDouble() / totalFrames * 100.0).coerceIn(0.0, 100.0)
                return ProgressUpdate(progressValue, 0.0)
            }
        }

        return null
    }
}
