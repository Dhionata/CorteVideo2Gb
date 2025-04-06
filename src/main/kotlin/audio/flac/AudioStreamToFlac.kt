package audio.flac

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.AudioStream
import java.io.File

interface AudioStreamToFlac {

    val streamsImplementations: Set<Streams>
        get() = setOf(FfprobeStreams(), MediainfoStreams())

    fun convertToFlacAllUnsupported(
        inputFile: File, commandRunner: CommandRunner = CommandRunnerDefault(),
    ): Set<File>

    fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
        commandRunner: CommandRunner,
    ): File?

    fun mapToAudioStream(
        inputFile: File,
        ffmpegCommand: MutableList<String>,
    ): List<AudioStream>
}
