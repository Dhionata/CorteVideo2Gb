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

    override fun selectVideoFiles(many: Boolean): List<File> {
        val fileChooser = createFileChooser(many)
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            if (fileChooser.selectedFiles.isNotEmpty()) {
                handleFileSelection(fileChooser.selectedFiles.toList(), many)
            } else if (fileChooser.selectedFile != null) {
                handleFileSelection(listOf(fileChooser.selectedFile), many)
            } else {
                throw RuntimeException("Can't define the file(s) in fileChooser!")
            }
        } else {
            exitProcess(0)
        }
    }

    private fun createFileChooser(split: Boolean): JFileChooser {
        return JFileChooser().apply {
            currentDirectory = lastDirectory
            fileSelectionMode = JFileChooser.FILES_ONLY
            if (split) {
                isMultiSelectionEnabled = true
            }
            dialogTitle = messages.getString("dialogTitle")
        }
    }

    private fun handleFileSelection(files: List<File>, split: Boolean): List<File> {
        if (files.size < 2) {
            files.forEach { file ->
                logger.info("Selected file: ${file.absolutePath} is ${file.length()} in size")
                if (file.length() <= 2_000_000_000 && file.extension == "mp4" && split) {
                    if (notifier.smallFile() == 0) {
                        return selectVideoFiles(split)
                    } else {
                        logger.info("User chose not to proceed.")
                        exitProcess(0)
                    }
                }
            }
        }
        lastDirectory = files.first().parentFile
        return files
    }
}
