package ui

import interfaces.VideoFileSelector
import java.io.File
import java.nio.file.Paths
import javax.swing.JFileChooser
import kotlin.apply
import kotlin.system.exitProcess

class JFileChooserVideoFileSelector : VideoFileSelector {
    override fun selectFile(): File {
        val fileChooser = JFileChooser().apply {
            currentDirectory = File(Paths.get(System.getProperty("user.home"), "Videos").toString())
            fileSelectionMode = JFileChooser.FILES_ONLY
        }
        fileChooser.dialogTitle = "Selecione um arquivo de vídeo"
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            fileChooser.selectedFile
        } else {
            exitProcess(0)
        }
    }
}
