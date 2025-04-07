package ui.fileSelector

import data.fileUtilities.FileUtilities
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.*
import java.util.logging.Logger
import javax.swing.JFileChooser
import kotlin.system.exitProcess

class JFileChooserVideoFileSelector(
    private val userNotifier: UserNotifier,
    private val fileUtilities: FileUtilities,
    private val messages: ResourceBundle,
) : VideoFileSelector {
    private val logger: Logger = Logger.getLogger(this.javaClass.name)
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
                    userNotifier.showWarning(
                        "Todos Arquivos selecionados de ${fileChooser.selectedFiles.first().parentFile} está vazio!\nSelecione outros arquivos"
                    )
                    selectVideoFiles(many, ignoreSize)
                }
            } else if (fileChooser.selectedFile != null) {
                if (fileUtilities.areItEmpty(fileChooser.selectedFile)) {
                    userNotifier.showWarning(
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
                    if (userNotifier.smallFile() == 0) {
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
