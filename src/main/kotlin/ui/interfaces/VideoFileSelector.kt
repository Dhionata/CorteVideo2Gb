package ui.interfaces

import java.io.File

interface VideoFileSelector {
    fun selectVideoFiles(split: Boolean = false): List<File>
}
