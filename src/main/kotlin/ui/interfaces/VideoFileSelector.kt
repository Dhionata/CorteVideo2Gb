package ui.interfaces

import java.io.File

interface VideoFileSelector {
    fun selectVideoFile(split: Boolean = false): File
}
