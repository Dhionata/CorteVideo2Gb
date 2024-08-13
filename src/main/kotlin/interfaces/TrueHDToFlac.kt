package interfaces

import data.CommandRunnerImp
import ffprobe.FfprobeStreams
import java.io.File

interface TrueHDToFlac {
    fun convertTrueHDToFLAC(
        inputFile: File, commandRunner: CommandRunner = CommandRunnerImp(), streams: Streams = FfprobeStreams()
    ): List<File>
}
