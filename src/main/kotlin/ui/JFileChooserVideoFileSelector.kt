package ui

import data.Message
import ui.interfaces.UserNotifier
import ui.interfaces.VideoFileSelector
import java.io.File
import java.nio.file.Paths
import java.util.logging.Logger
import javax.swing.JFileChooser
import kotlin.apply
import kotlin.system.exitProcess

class JFileChooserVideoFileSelector(private val notifier: UserNotifier = JOptionPaneUserNotifier()) :
    VideoFileSelector {
    private val logger = Logger.getLogger(this.javaClass.name)
    private lateinit var fileSelected: File
    private var lastDirectory: File = File(Paths.get(System.getProperty("user.home"), "Videos").toString())
    private val messages = Message().messages

    override fun selectVideoFile(): File {
        val fileChooser = JFileChooser().apply {
            currentDirectory = lastDirectory
            fileSelectionMode = JFileChooser.FILES_ONLY
        }
        fileChooser.dialogTitle = messages.getString("dialogTitle")
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            fileSelected = fileChooser.selectedFile
            lastDirectory = fileSelected.parentFile
            logger.info("Selected file: ${fileSelected.absolutePath} is ${fileSelected.length()} in size")
            if (fileSelected.length() <= 2_000_000_000 && fileSelected.extension == "mp4" && notifier.smallFile() ==
                0
            ) {
                selectVideoFile()
            } else {
                logger.info("User chose not to proceed.User chose not to proceed.")
                exitProcess(0)
            }
            fileSelected
        } else {
            exitProcess(0)
        }
    }
}
