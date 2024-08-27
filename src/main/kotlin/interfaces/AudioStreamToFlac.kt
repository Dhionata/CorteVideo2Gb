package interfaces

import data.CommandRunnerImp
import ffprobe.FfprobeStreams
import java.io.File

interface AudioStreamToFlac {
    fun convertToFLAC(
        inputFile: File, commandRunner: CommandRunner = CommandRunnerImp(), streams: Streams = FfprobeStreams()
    ): List<File>
}
