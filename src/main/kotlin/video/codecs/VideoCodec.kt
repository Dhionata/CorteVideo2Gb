package video.codecs

import java.io.File

interface VideoCodec {
    fun reencode(videoFile: File, flacFiles: List<File> = emptyList()): File
}
