package ui.interfaces

import ui.JOptionPaneUserNotifier
import java.io.File

interface UserNotifier {
    var progressFrame: JOptionPaneUserNotifier.ProgressFrame
    fun showError(message: String)
    fun showWarning(message: String)
    fun showInfo(message: String)
    fun again(): Boolean
    fun option(): Int
    fun selectAudioStreams(
        audioStreams1: List<Map<String, String>>,
        audioStreams2: List<Map<String, String>>,
        file1: File,
        file2: File,
    ): List<Pair<File, Map<String, String>>>

    fun smallFile(): Int
    fun noFreeSpace()
    fun codecSelection(availableCodecs: Array<String>): String
}
