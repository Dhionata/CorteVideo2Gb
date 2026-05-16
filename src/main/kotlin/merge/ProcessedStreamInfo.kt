package merge

import data.streams.audio.AudioStream
import java.io.File

/**
 * Data class representing an audio stream that has been prepared for merging.
 *
 * It contains information about the physical file containing the stream (which may be a temporary
 * converted file), its index within that file, and the logical stream metadata.
 *
 * @property inputFile The physical file containing this audio stream.
 * @property streamIndexInFile The FFmpeg index of this stream within the [inputFile].
 * @property originalStream The metadata object describing the stream's properties.
 */
data class ProcessedStreamInfo(
    val inputFile: File,
    val streamIndexInFile: String,
    val originalStream: AudioStream,
)
