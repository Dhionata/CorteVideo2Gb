package audio.flac

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.AudioStream
import java.io.File

interface AudioStreamToFlac {
    fun convertToFlacAllUnsupported(
        inputFile: File, commandRunner: CommandRunner = CommandRunnerDefault(), streamsImplementations: Set<Streams> = setOf(FfprobeStreams(), MediainfoStreams()),
    ): Set<File>

    fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
        commandRunner: CommandRunner,
        streamsImplementations: Set<Streams>,
    ): File?

    fun mapToAudioStream(
        inputFile: File,
        ffmpegCommand: MutableList<String>,
        streams: Set<Streams> = setOf<Streams>(FfprobeStreams(), MediainfoStreams()),
    ): List<AudioStream>
}
