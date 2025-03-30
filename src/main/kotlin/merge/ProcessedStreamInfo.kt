package merge

import data.streams.audio.AudioStream
import java.io.File

data class ProcessedStreamInfo(
    val inputFile: File,
    val streamIndexInFile: String,
    val originalStream: AudioStream,
)
