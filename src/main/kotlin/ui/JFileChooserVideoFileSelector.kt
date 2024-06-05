package ui

import ui.interfaces.VideoFileSelector
import java.io.File
import java.nio.file.Paths
import java.util.logging.Logger
import javax.swing.JFileChooser
import kotlin.apply
import kotlin.system.exitProcess

class JFileChooserVideoFileSelector : VideoFileSelector {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun selectFile(): File {
        val fileChooser = JFileChooser().apply {
            currentDirectory = File(Paths.get(System.getProperty("user.home"), "Videos").toString())
            fileSelectionMode = JFileChooser.FILES_ONLY
        }
        fileChooser.dialogTitle = "Selecione um arquivo de vídeo"
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            fileChooser.selectedFile.also {
                logger.info("Arquivo selecionado: ${fileChooser.selectedFile.absolutePath}")
            }
        } else {
            exitProcess(0)
        }
    }
}
