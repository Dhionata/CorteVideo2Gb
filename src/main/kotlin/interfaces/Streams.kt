package interfaces

import java.io.File

interface Streams {
    fun getStreamsInfo(file: File): List<Map<String, String>>
    fun getDuration(file: File): Double
    fun getAudioStreams(file: File): List<Map<String, String>>
    fun getTotalVideoDuration(files: List<File>): Double
    fun getVideoStream(file: File): Map<String, String>
    fun getVideoBitrate(file: File): Int
    fun getUnsupportedAudioStreams(file: File): List<Pair<Int, Map<String, String>>>
}
