package ui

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

    override fun selectVideoFile(): File {
        val fileChooser = JFileChooser().apply {
            currentDirectory = lastDirectory
            fileSelectionMode = JFileChooser.FILES_ONLY
        }
        fileChooser.dialogTitle = "Selecione um arquivo de vídeo"
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            fileSelected = fileChooser.selectedFile
            lastDirectory = fileSelected.parentFile
            logger.info("Arquivo selecionado: ${fileSelected.absolutePath} tem ${fileSelected.length()} de tamanho")
            if (fileSelected.length() <= 2_000_000_000) {
                if (notifier.smallFile() == 0) {
                    selectVideoFile()
                } else {
                    logger.info("Usuário optou por não prosseguir.")
                    exitProcess(0)
                }
            }
            fileSelected
        } else {
            exitProcess(0)
        }
    }
}
