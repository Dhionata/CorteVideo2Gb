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
    private lateinit var fileSelected: File
    private var lastDirectory: File = File(Paths.get(System.getProperty("user.home"), "Videos").toString())

    override fun selectFile(): File {
        val fileChooser = JFileChooser().apply {
            currentDirectory = lastDirectory
            fileSelectionMode = JFileChooser.FILES_ONLY
        }
        fileChooser.dialogTitle = "Selecione um arquivo de vídeo"
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            fileSelected = fileChooser.selectedFile
            lastDirectory = fileSelected.parentFile
            fileChooser.selectedFile.also {
                logger.info("Arquivo selecionado: ${it.absolutePath}")
            }
        } else {
            exitProcess(0)
        }
    }
}
