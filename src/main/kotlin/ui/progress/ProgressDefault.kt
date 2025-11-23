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
import kotlin.system.exitProcess
import org.slf4j.LoggerFactory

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
                            exitProcess(0)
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
            statusLabel.text =
                    "${messages.getString("tempo_restante")}: ${String.format("%.2f", estimatedTimeRemaining)}s"
        }
    }

    override fun handleProgressUpdate(line: String, totalDuration: Double) {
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
        }
    }

    private fun processLine(line: String): Pair<Double, Double>? {
        return if (line.contains("time=") && line.contains("speed=")) {
            val timeRegex = """time=([\d:.]+)""".toRegex()
            val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

            val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
            val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

            logger.debug("Time Match: $timeMatch")
            logger.debug("Speed Match: $speedMatch")

            if (timeMatch != null && speedMatch != null) {
                val currentTime = timeCalculator.parseTimeToSeconds(timeMatch)
                val speed = speedMatch.toDouble()

                logger.debug("Current Time: $currentTime")
                logger.debug("Speed: $speed")

                Pair(currentTime, speed)
            } else {
                logger.debug("Failed to parse time or speed from line: $line")
                null
            }
        } else {
            logger.debug("Line does not contain time or speed information: $line")
            null
        }
    }

    override fun close() {
        frame.dispose()
        process?.destroy()
    }
}
