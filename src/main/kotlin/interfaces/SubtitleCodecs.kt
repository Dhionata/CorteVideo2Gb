package interfaces

import org.mozilla.universalchardet.UniversalDetector
import java.io.File
import java.nio.charset.Charset

interface SubtitleCodecs {
    val universalDetector: UniversalDetector

    fun getSupportedSubtitleCodecs(): List<String>
    fun convertSubtitleIfNeeded(subtitleFile: File, targetCodec: String, charEncoding: String)
    fun charset(file: File): Charset?
}
