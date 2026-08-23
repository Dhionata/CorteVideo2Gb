package ui.fileSelector

import java.io.File

/**
 * Functional interface for providing raw file and directory selections from the UI.
 */
fun interface RawSelectionProvider {
    fun selectRawPaths(many: Boolean, lastDirectory: File?): List<File>
}
