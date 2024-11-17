package data.fileUtilities

import java.io.File

interface FileUtilities {

    fun generateUniqueFileName(file: File): File
    fun clearDirectory(dir: File)
    fun openOnExit(file: File)
    fun areItEmpty(file: File): Boolean
}
