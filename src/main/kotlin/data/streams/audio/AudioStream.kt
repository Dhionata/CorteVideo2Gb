// Kotlin
package data.streams.audio

import java.io.File

interface AudioStream {
    val index: String?
    val language: String?
    val codec: String?
    val sampleRate: String?
    val channels: String?
    val bitrate: String?
    val title: String?
    val originalSourceFile: File?
}
