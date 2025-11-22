package ui.modern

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
import ui.progress.Progress

class ModernProgress(
        private val timeCalculator: TimeCalculator,
        private val messages: ResourceBundle,
        override var process: Process? = null,
) : Progress {
    companion object {
        private val logger = LoggerFactory.getLogger(ModernProgress::class.java)
    }

    private val progressBar: JProgressBar = JProgressBar(0, 10000)
    private val statusLabel = JLabel(messages.getString("tempo_restante"))
    private val frame = JFrame(messages.getString("progresso_do_comando"))
    private var userCancelled: Boolean = false

    init {
        logger.info("ModernProgress called")
        progressBar.isStringPainted = true
        progressBar.string = "0.00%"
        val panel =
                JPanel().apply {
                    layout = BoxLayout(this, BoxLayout.Y_AXIS)
                    border = javax.swing.border.EmptyBorder(10, 10, 10, 10)
                    add(statusLabel)
                    add(javax.swing.Box.createVerticalStrut(5))
                    add(progressBar)
                }
        frame.apply {
            defaultCloseOperation = JFrame.DISPOSE_ON_CLOSE
            isAutoRequestFocus = false
            contentPane.add(panel)
            setLocationRelativeTo(null)
            pack()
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
                val estimatedTimeRemaining =
                        ((totalDuration - currentTime) / speed).coerceAtLeast(0.0)
                updateProgress(progressValue, estimatedTimeRemaining)
            }
        }
    }

    private fun processLine(line: String): Pair<Double, Double>? {
        return if (line.contains("time=") && line.contains("speed=")) {
            val timeRegex = """time=([\d:.]+)""".toRegex()
            val speedRegex = """speed=\s*([\d.]+)\s*x""".toRegex()

            val timeMatch = timeRegex.find(line)?.groupValues?.getOrNull(1)
            val speedMatch = speedRegex.find(line)?.groupValues?.getOrNull(1)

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

    override fun close() {
        frame.dispose()
        process?.destroy()
    }
}
