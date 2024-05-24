import interfaces.VideoFileSelector
import java.io.File
import javax.swing.JFileChooser

// Implementation of video file selector
class JFileChooserVideoFileSelector : VideoFileSelector {
    override fun selectFile(): File? {
        val fileChooser = JFileChooser()
        fileChooser.dialogTitle = "Selecione um arquivo de vídeo"
        val userSelection = fileChooser.showOpenDialog(null)
        return if (userSelection == JFileChooser.APPROVE_OPTION) {
            fileChooser.selectedFile
        } else {
            null
        }
    }
}
