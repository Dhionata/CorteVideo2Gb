package interfaces

import data.CommandRunnerImp
import ffprobe.FfprobeStreams
import java.io.File

interface MkvToMp4 {
    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerImp(),
        streams: Streams = FfprobeStreams()
    ): String
}
