package merge

import data.streams.audio.AudioStream
import java.io.File

data class ProcessedStreamInfo(
    val inputFile: File,           // Arquivo a ser usado no comando (-i)
    val streamIndexInFile: String, // Índice do stream DENTRO desse arquivo (e.g., "0" para FLAC)
    val originalStream: AudioStream,  // Informação original (para metadados, etc.)
)
