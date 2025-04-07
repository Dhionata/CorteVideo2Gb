package audio.flac

import data.streams.Streams
import data.streams.audio.AudioStream
import java.io.File

interface AudioStreamToFlac {

    val streamsImplementations: Set<Streams>

    fun convertToFlacAllUnsupported(
        inputFile: File,
    ): Set<File>

    fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
    ): File?

    fun mapToAudioStream(
        inputFile: File,
        ffmpegCommand: MutableList<String>,
    ): List<AudioStream>
}
