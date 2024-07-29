package interfaces

import java.io.File

interface TrueHDToFlac {
    fun convertTrueHDToFLAC(inputFile: File, commandRunner: CommandRunner, streams: Streams): List<File>
}
