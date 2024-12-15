package audio.flac

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import java.io.File

interface AudioStreamToFlac {
    fun convertToFLAC(
        inputFile: File, commandRunner: CommandRunner = CommandRunnerDefault(), streamsImplementations: List<Streams> = listOf(FfprobeStreams(), MediainfoStreams()),
    ): List<File>
}
