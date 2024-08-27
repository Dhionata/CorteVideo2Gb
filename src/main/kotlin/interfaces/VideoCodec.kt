package interfaces

import java.io.File

interface VideoCodec {
    fun buildAndRunCommand(videoFile: File, flacFiles: List<File> = emptyList()): File
}
