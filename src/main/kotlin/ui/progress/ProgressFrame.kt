package ui.progress

import data.Message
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

class ProgressFrame(var process: Process? = null) : Progress {
    private val messages = Message().messages
    private val logger = Logger.getLogger(this.javaClass.name)
    private val progressBar: JProgressBar = JProgressBar(0, 10000)  // 0 to 10000 for two decimal places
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

    override fun updateProgress(progress: Double, status: String) {  // Changed to Double
        if (!frame.isVisible) {
            frame.isVisible = true
        }
        val progressInt = (progress * 100).toInt()  // Scale to 10000
        progressBar.value = progressInt
        progressBar.string = String.format("%.2f%%", progress)
        statusLabel.text = status
    }

    override fun close() {
        frame.dispose()
    }

    override fun handleProgressUpdate(
        line: String,
        totalDuration: Double,
        notifier: Progress,
        timeCalculator: TimeCalculator,
    ) {
        val result = processLine(line, timeCalculator)

        if (result != null) {
            val (currentTime, speed) = result

            if (totalDuration > 0) {
                val progress = (currentTime / totalDuration * 100).coerceAtLeast(0.0).coerceAtMost(100.0)
                val estimatedTimeRemaining = ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)

                val progressText = "${messages.getString("tempo_restante")}: ${"%.2f".format(estimatedTimeRemaining)}s"

                notifier.updateProgress(progress, progressText)

                logger.info("progress: $progress seconds remaining: $estimatedTimeRemaining")
            }
        }
    }

    private fun processLine(line: String, timeCalculator: TimeCalculator): Pair<Double, Double>? {
        return if (line.contains("time=") && line.contains("speed=")) {
            val timeRegex = """time=([\d:.]+)""".toRegex()
            val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

            val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
            val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

            logger.info("Time Match: $timeMatch")
            logger.info("Speed Match: $speedMatch")

            if (timeMatch != null && speedMatch != null) {
                val currentTime = timeCalculator.parseTimeToSeconds(timeMatch)
                val speed = speedMatch.toDouble()
                Pair(currentTime, speed)
            } else {
                null
            }
        } else {
            null
        }
    }
}
