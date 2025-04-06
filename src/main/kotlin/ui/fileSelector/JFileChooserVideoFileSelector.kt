package ui.fileSelector

import data.Message
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.*
import java.util.logging.Logger
import javax.swing.JFileChooser
import kotlin.system.exitProcess

class JFileChooserVideoFileSelector(
    private val notifier: UserNotifier = JOptionPaneUserNotifier(),
    private val logger: Logger = Logger.getLogger(JFileChooserVideoFileSelector::class.java.name),
    private val messages: ResourceBundle = Message().messages,
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : VideoFileSelector {
    private lateinit var lastDirectory: File

    override fun selectVideoFiles(many: Boolean, ignoreSize: Boolean): List<File> {
        val fileChooser = createFileChooser(many)
        val userSelection = fileChooser.showOpenDialog(null)

        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            if (fileChooser.selectedFiles.isNotEmpty()) {
                val filteredSelectedFiles = fileChooser.selectedFiles.filter { !fileUtilities.areItEmpty(it) }

                if (filteredSelectedFiles.isNotEmpty()) {
                    handleFileSelection(filteredSelectedFiles, ignoreSize)
                } else {
                    notifier.showWarning(
                        "Todos Arquivos selecionados de ${fileChooser.selectedFiles.first().parentFile} está vazio!\nSelecione outros arquivos"
                    )
                    selectVideoFiles(many, ignoreSize)
                }
            } else if (fileChooser.selectedFile != null) {
                if (fileUtilities.areItEmpty(fileChooser.selectedFile)) {
                    notifier.showWarning(
                        "Arquivo ${fileChooser.selectedFile.name} está vazio!\nSelecione outro arquivo"
                    )
                    selectVideoFiles(many, ignoreSize)
                } else {
                    handleFileSelection(listOf(fileChooser.selectedFile), ignoreSize)
                }
            } else {
                throw RuntimeException("Can't define the file(s) in fileChooser!")
            }
        } else {
            exitProcess(0)
        }
    }

    private fun createFileChooser(many: Boolean): JFileChooser {
        return JFileChooser().apply {
            if (::lastDirectory.isInitialized) {
                currentDirectory = lastDirectory
            }
            fileSelectionMode = JFileChooser.FILES_ONLY
            if (many) {
                isMultiSelectionEnabled = true
            }
            dialogTitle = messages.getString("dialogTitle")
        }
    }

    private fun handleFileSelection(files: List<File>, ignoreSize: Boolean): List<File> {
        if (files.size < 2) {
            files.forEach { file ->
                logger.info("Selected file: ${file.path} is ${file.length()} in size")
                if (file.length() <= 2_000_000_000 && file.extension == "mp4" && ignoreSize == false) {
                    if (notifier.smallFile() == 0) {
                        return selectVideoFiles()
                    } else {
                        logger.info("User choose not to proceed.")
                        exitProcess(0)
                    }
                }
            }
        }
        lastDirectory = files.first().parentFile
        return files
    }
}
