package ui.progress

import data.timeCalculator.TimeCalculator
import org.slf4j.LoggerFactory
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.util.*
import javax.swing.*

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
    private val lineParser = ProgressLineParser(timeCalculator)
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
            ui.AppWindowIconLoader.applyTo(this)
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
        val parsed = lineParser.parse(line, totalDuration, totalFrames)
        if (parsed != null) {
            logger.debug("progress: {}, seconds remaining: {}", parsed.progressPercent, parsed.estimatedSecondsRemaining)
            updateProgress(parsed.progressPercent, parsed.estimatedSecondsRemaining)
        } else if (line.contains("time=") && !line.contains("time=N/A")) {
            logger.warn("Failed to parse progress line: $line")
        }
    }

    override fun close() {
        frame.dispose()
        process?.destroy()
    }
}
