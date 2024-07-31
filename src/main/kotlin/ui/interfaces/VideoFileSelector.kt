package ui.interfaces

import java.io.File

interface VideoFileSelector {
    fun selectVideoFiles(many: Boolean = false): List<File>
}
