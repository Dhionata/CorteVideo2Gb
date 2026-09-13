package ui.fileSelector

import java.io.File

/**
 * Provider responsible for opening a file chooser dialog specifically for subtitle files (.srt, .ass).
 */
fun interface SubtitleSelectionProvider {
    /**
     * Prompts the user to select a subtitle file.
     *
     * @param lastDirectory The initial directory to display in the chooser dialog, or `null`.
     * @return The selected [File], or `null` if the user cancelled the dialog.
     */
    fun selectSubtitlePath(lastDirectory: File?): File?
}
