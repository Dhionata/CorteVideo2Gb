package mp4.converter

import java.io.File

interface ConverterMp4 {

    fun convertToMp4(file: File): File
}
