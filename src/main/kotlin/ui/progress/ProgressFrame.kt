package ui.progress

import data.Message
import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.util.logging.Logger
import javax.swing.BoxLayout
import javax.swing.JFrame
import javax.swing.JLabel
import javax.swing.JPanel
import javax.swing.JProgressBar
import kotlin.system.exitProcess

class ProgressFrame(
    private val process: Process? = null,
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator(),
) : Progress {
    private val messages = Message().messages
    private val logger = Logger.getLogger(this.javaClass.name)
    private val progressBar: JProgressBar = JProgressBar(0, 10000)
    private val statusLabel = JLabel(messages.getString("tempo_restante"))
    private val frame = JFrame(messages.getString("progresso_do_comando"))
    override var userCancelled: Boolean = false

    init {
        logger.info("ProgressFrame called")
        progressBar.isStringPainted = true
        progressBar.string = "0.00%"
        val panel = JPanel().apply {
            layout = BoxLayout(this, BoxLayout.Y_AXIS)
            add(statusLabel)
            add(progressBar)
        }
        frame.apply {
            defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            isAutoRequestFocus = false
            contentPane.add(panel)
            setLocationRelativeTo(null)
            pack()
            isResizable = false
            addWindowListener(object : WindowAdapter() {
                override fun windowClosing(e: WindowEvent?) {
                    process?.destroy()
                    userCancelled = true
                    logger.warning("Process destroyed because window was closed.\n$e")
                    exitProcess(0)
                }
            })
        }
    }

    override fun updateProgress(progress: Double, estimatedTimeRemaining: Double) {
        logger.info("Progress: $progress, Estimated Time Remaining: $estimatedTimeRemaining")
        if (!frame.isVisible) {
            frame.isVisible = true
        }
        val progressInt = (progress * 100).toInt()
        progressBar.value = progressInt
        progressBar.string = String.format("%.2f%%", progress)
        statusLabel.text = "${messages.getString("tempo_restante")}: ${"%.2f".format(estimatedTimeRemaining)}s"
    }

    override fun handleProgressUpdate(line: String, totalDuration: Double) {
        val result = processLine(line)
        if (result != null) {
            val (currentTime, speed) = result
            if (totalDuration > 0) {
                val progressValue = (currentTime / totalDuration * 100).coerceIn(0.0, 100.0)
                logger.fine("progressValue: $progressValue")

                val estimatedTimeRemaining = ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)
                logger.fine("estimatedTimeRemaining: $estimatedTimeRemaining")

                updateProgress(progressValue, estimatedTimeRemaining)
                logger.fine("progress: $progressValue, seconds remaining: $estimatedTimeRemaining")
            }
        }
    }

    private fun processLine(line: String): Pair<Double, Double>? {
        return if (line.contains("time=") && line.contains("speed=")) {
            val timeRegex = """time=([\d:.]+)""".toRegex()
            val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

            val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
            val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

            logger.fine("Time Match: $timeMatch")
            logger.fine("Speed Match: $speedMatch")

            if (timeMatch != null && speedMatch != null) {
                val currentTime = timeCalculator.parseTimeToSeconds(timeMatch)
                val speed = speedMatch.toDouble()

                logger.fine("Current Time: $currentTime")
                logger.fine("Speed: $speed")

                Pair(currentTime, speed)
            } else {
                logger.fine("Failed to parse time or speed from line: $line")
                null
            }
        } else {
            logger.fine("Line does not contain time or speed information: $line")
            null
        }
    }

    override fun close() {
        frame.dispose()
        process?.destroy()
    }
}
