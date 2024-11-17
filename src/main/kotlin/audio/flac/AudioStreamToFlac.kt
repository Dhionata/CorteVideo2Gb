package audio.flac

import data.command.CommandRunner
import data.command.CommandRunnerImp
import data.streams.FfprobeStreams
import data.streams.Streams
import java.io.File

interface AudioStreamToFlac {
    fun convertToFLAC(
        inputFile: File, commandRunner: CommandRunner = CommandRunnerImp(), streams: Streams = FfprobeStreams(),
    ): List<File>
}
