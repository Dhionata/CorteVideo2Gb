package ui.interfaces


import data.Message
import interfaces.Progress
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
    private val progressBar: JProgressBar = JProgressBar(0, 100)
    private val statusLabel = JLabel(messages.getString("tempo_restante"))
    private val frame = JFrame(messages.getString("progresso_do_comando"))
    var userCancelled = false

    init {
        logger.info("ProgressFrame called")

        progressBar.value = 0
        progressBar.isStringPainted = true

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
                    logger.info("Process destroyed because window was closed.\n$e")
                    exitProcess(0)
                }
            })
        }
    }

    override fun updateProgress(progress: Int, status: String) {
        if (!frame.isVisible) {
            frame.isVisible = true
        }
        progressBar.value = progress
        statusLabel.text = status
    }

    override fun close() {
        frame.dispose()
    }
}
