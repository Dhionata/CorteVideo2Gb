package ui

import data.Message
import ui.interfaces.UserNotifier
import ui.interfaces.VideoFileSelector
import java.io.File
import java.nio.file.Paths
import java.util.ResourceBundle
import java.util.logging.Logger
import javax.swing.JFileChooser
import kotlin.system.exitProcess

class JFileChooserVideoFileSelector(
    private val notifier: UserNotifier = JOptionPaneUserNotifier(),
    private val logger: Logger = Logger.getLogger(JFileChooserVideoFileSelector::class.java.name),
    private val messages: ResourceBundle = Message().messages,
    private var lastDirectory: File = File(Paths.get(System.getProperty("user.home"), "Videos").toString())
) : VideoFileSelector {

    override fun selectVideoFile(): File {
        val fileChooser = createFileChooser()
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            handleFileSelection(fileChooser.selectedFile)
        } else {
            exitProcess(0)
        }
    }

    private fun createFileChooser(): JFileChooser {
        return JFileChooser().apply {
            currentDirectory = lastDirectory
            fileSelectionMode = JFileChooser.FILES_ONLY
            dialogTitle = messages.getString("dialogTitle")
        }
    }

    private fun handleFileSelection(file: File): File {
        logger.info("Selected file: ${file.absolutePath} is ${file.length()} in size")
        if (file.length() <= 2_000_000_000 && file.extension == "mp4") {
            if (notifier.smallFile() == 0) {
                return selectVideoFile()
            } else {
                logger.info("User chose not to proceed.")
                exitProcess(0)
            }
        }
        lastDirectory = file.parentFile
        return file
    }
}
