package interfaces

import java.io.File

interface MkvToMp4 {
    fun convertToMp4(inputFile: File, parentDir: File): String
}
