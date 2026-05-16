package data.streams.subtitle

import data.streams.StreamUtils
import java.io.File

/**
 * A concrete implementation of [SubtitleStream] that unifies metadata from different providers.
 *
 * It maps raw property maps from analysis tools into standard [SubtitleStream] properties and determines
 * whether the subtitle format is text-based. It also provides a factory method to merge data from multiple providers.
 */
class SimplifiedSubtitleStream(
    override var originalFile: File? = null,
    override var index: String? = null,
    override var codec: String? = null,
    override var language: String? = null,
    override var title: String? = null,
) : SubtitleStream {

    private val textBasedCodecs = setOf("subrip", "ass", "mov_text", "ssa", "webvtt", "subviewer", "srt", "sami", "text")

    override val isTextBased: Boolean
        get() = textBasedCodecs.contains(codec?.lowercase())

    constructor(streamMap: Map<String, String>, originalSourceFile: File?) : this() {
        this.originalFile = originalSourceFile
        this.index = streamMap["index"] ?: streamMap["StreamOrder"]
        this.codec = streamMap["codec_name"] ?: streamMap["Format"]
        this.language = streamMap["tags.language"] ?: streamMap["Language"]
        this.title = streamMap["tags.title"] ?: streamMap["Title"]
    }

    companion object {
        internal fun createFromProviders(providers: List<SubtitleStream>, originalFile: File): SimplifiedSubtitleStream {
            val merged = SimplifiedSubtitleStream(originalFile = originalFile)
            merged.index = StreamUtils.mergeProperty("index", providers, SubtitleStream::index)
            merged.codec = StreamUtils.mergeProperty("codec", providers, SubtitleStream::codec)
            merged.language = StreamUtils.mergeProperty("language", providers, SubtitleStream::language)
            merged.title = StreamUtils.mergeProperty("title", providers, SubtitleStream::title)
            return merged
        }
    }
}
