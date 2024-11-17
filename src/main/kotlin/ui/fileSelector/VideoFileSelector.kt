package ui.fileSelector

import java.io.File

interface VideoFileSelector {
    fun selectVideoFiles(many: Boolean = false, ignoreSize: Boolean = false): List<File>
}
