package mp4.converter

import data.streams.Streams
import java.io.File

interface ConverterMp4 {
    val streamsImplementations: Set<Streams>

    fun convertToMp4(
        inputFile: File,
    ): File
}
