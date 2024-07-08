package interfaces

import java.io.File

interface Streams {
    fun getStreamsInfo(file: File): List<Map<String, String>>
    fun getDuration(file: File): Double
}
