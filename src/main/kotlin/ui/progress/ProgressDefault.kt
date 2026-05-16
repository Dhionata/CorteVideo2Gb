package ui.progress

import data.timeCalculator.TimeCalculator
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.util.*
import javax.swing.BoxLayout
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JProgressBar
import javax.swing.SwingUtilities
import org.slf4j.LoggerFactory

/**
 * Default implementation of the [Progress] interface using Swing.
 *
 * It displays a [JFrame] with a [JProgressBar] and a status label. It parses output lines
 * from a running process (specifically looking for FFmpeg-style `time=` and `speed=` output)
 * to calculate and display the current progress percentage and estimated time remaining.
 *
 * @property timeCalculator Service used to parse time strings into seconds.
 * @property messages Resource bundle for localized text.
 * @property process The external process being monitored.
 */
class ProgressDefault(
    private val timeCalculator: TimeCalculator,
    private val messages: ResourceBundle,
    override var process: Process? = null,
) : Progress {
    companion object {
        private val logger = LoggerFactory.getLogger(ProgressDefault::class.java)
    }

    private val progressBar: JProgressBar = JProgressBar(0, 10000)
    private val statusLabel = JLabel(messages.getString("tempo_restante"))
    private val frame = JFrame(messages.getString("progresso_do_comando"))
    private var userCancelled: Boolean = false

    override val wasCancelled: Boolean
        get() = userCancelled

    init {
        logger.info("ProgressDefault called")
        progressBar.isStringPainted = true
        progressBar.string = "0.00%"
        val panel =
            JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                add(statusLabel)
                add(progressBar)
            }
        frame.apply {
            defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            isAutoRequestFocus = false
            contentPane.add(panel)
            pack()
            setLocationRelativeTo(null)
            isResizable = false
            addWindowListener(
                object : WindowAdapter() {
                    override fun windowClosing(e: WindowEvent?) {
                        process?.destroy()
                        userCancelled = true
                        logger.warn("Process destroyed because window was closed.\n$e", e)
                        frame.dispose()
                    }
                }
            )
        }
    }

    override fun updateProgress(progress: Double, estimatedTimeRemaining: Double) {
        logger.info("Progress: $progress, Estimated Time Remaining: $estimatedTimeRemaining")
        SwingUtilities.invokeLater {
            if (!frame.isVisible) {
                frame.isVisible = true
            }
            val progressInt = (progress * 100).toInt()
            progressBar.value = progressInt
            progressBar.string = String.format("%.2f%%", progress)
            if (estimatedTimeRemaining > 0) {
                statusLabel.text =
                    "${messages.getString("tempo_restante")}: ${String.format("%.2f", estimatedTimeRemaining)}s"
            } else {
                statusLabel.text = messages.getString("tempo_restante") + ": ..."
            }
        }
    }

    override fun handleProgressUpdate(line: String, totalDuration: Double, totalFrames: Long?) {
        val result = processLine(line)
        if (result != null) {
            val (currentTime, speed) = result
            if (totalDuration > 0) {
                val progressValue = (currentTime / totalDuration * 100).coerceIn(0.0, 100.0)
                logger.debug("progressValue: $progressValue")

                val estimatedTimeRemaining =
                    ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)
                logger.debug("estimatedTimeRemaining: $estimatedTimeRemaining")

                updateProgress(progressValue, estimatedTimeRemaining)
                logger.debug("progress: $progressValue, seconds remaining: $estimatedTimeRemaining")
            }
        } else if (totalFrames != null && totalFrames > 0) {
            val frameRegex = """frame=\s*(\d+)""".toRegex()
            val frameMatch = frameRegex.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull()

            if (frameMatch != null) {
                val progressValue = (frameMatch.toDouble() / totalFrames * 100).coerceIn(0.0, 100.0)
                logger.debug("progressValue (frames): $progressValue")
                updateProgress(progressValue, 0.0)
            }
        } else {
            if (line.contains("time=") && !line.contains("time=N/A")) {
                logger.warn("Failed to parse progress line: $line")
            }
        }
    }

    private fun processLine(line: String): Pair<Double, Double>? {
        // Relaxed condition: check for time= OR speed=, or just try to match regexes directly
        // Some ffmpeg outputs might have them on different lines or slightly different formats
        val timeRegex = """time=\s*([\d:.]+)""".toRegex()
        val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

        val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
        val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

        if (timeMatch != null) {
            val currentTime = timeCalculator.parseTimeToSeconds(timeMatch)
            // If speed is missing, assume 1.0 or keep previous speed (not implemented here, so defaulting to 1.0 if needed or just 0.0 which might affect estimation)
            // But for now, let's require speed only if we want accurate estimation.
            // If speed is null, we can't calculate remaining time accurately based on speed, but we can show progress.

            val speed = speedMatch?.toDoubleOrNull() ?: 1.0 // Defaulting to 1.0 if speed is not found to avoid null return

            logger.debug("Current Time: $currentTime")
            logger.debug("Speed: $speed")

            return Pair(currentTime, speed)
        }

        return null
    }

    override fun close() {
        frame.dispose()
        process?.destroy()
    }
}
