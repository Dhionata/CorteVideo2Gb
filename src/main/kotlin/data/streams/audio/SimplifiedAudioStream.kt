package data.streams.audio

import data.streams.StreamUtils.mergeProperty
import org.slf4j.LoggerFactory
import java.io.File

/**
 * A concrete implementation of [AudioStream] that simplifies and unifies metadata from different providers.
 *
 * This class can be instantiated directly from a raw property map extracted by tools like ffprobe or mediainfo.
 * It also provides a factory method to merge multiple [AudioStream] instances (representing the same physical stream but analyzed by different tools) into a single, cohesive object.
 */
class SimplifiedAudioStream(
    override var index: String? = null,
    override var language: String? = null,
    override var codec: String? = null,
    override var sampleRate: String? = null,
    override var channels: String? = null,
    override var bitrate: String? = null,
    override var title: String? = null,
    override var originalSourceFile: File? = null,
) : AudioStream {

    constructor(streamMap: Map<String, String>, originalSourceFile: File?) : this() {
        this.index = streamMap["index"] ?: streamMap["@typeorder"] ?: streamMap["StreamOrder"]
        this.language = streamMap["language"] ?: streamMap["tags.language"] ?: streamMap["Language"]
        this.codec = streamMap["codec_name"] ?: streamMap["codec_long_name"] ?: streamMap["Format"] ?: streamMap["codec_tag_string"]
        this.sampleRate = streamMap["sample_rate"] ?: streamMap["SamplingRate"]
        this.channels = streamMap["channels"] ?: streamMap["Channels"]
        this.bitrate = streamMap["bit_rate"] ?: streamMap["tags.BPS"] ?: streamMap["tags.BPS-eng"] ?: streamMap["BitRate"] ?: streamMap["ts_packetsize"]
        this.title = streamMap["Title"] ?: streamMap["Format_Commercial_IfAny"] ?: streamMap["profile"] ?: streamMap["tags.title"]
        this.originalSourceFile = originalSourceFile
    }

    companion object {
        private val logger: org.slf4j.Logger = LoggerFactory.getLogger(SimplifiedAudioStream::class.java)

        internal fun createFromProviders(audioStreamsFromProviders: List<AudioStream>, originalFile: File): SimplifiedAudioStream {
            val merged = SimplifiedAudioStream()
            merged.originalSourceFile = originalFile

            merged.index = mergeProperty("index", audioStreamsFromProviders, AudioStream::index)
            merged.language = mergeProperty("language", audioStreamsFromProviders, AudioStream::language)
            merged.codec = mergeProperty("codec", audioStreamsFromProviders, AudioStream::codec)
            merged.sampleRate = mergeProperty("sampleRate", audioStreamsFromProviders, AudioStream::sampleRate)
            merged.channels = mergeProperty("channels", audioStreamsFromProviders, AudioStream::channels)
            merged.bitrate = mergeProperty("bitrate", audioStreamsFromProviders, AudioStream::bitrate)
            merged.title = mergeProperty("title", audioStreamsFromProviders, AudioStream::title)


            if (merged.index == null) {
                logger.warn("Stream created without an index from original file ${originalFile.name}. Streams inspected: $audioStreamsFromProviders")
            }

            return merged
        }
    }

    override fun toString(): String {
        return "\n-- AudioStream --\nindex: $index\nlanguage: $language\ncodec: $codec\nsampleRate: $sampleRate\nchannels: $channels\nbitrate: $bitrate\ntitle: $title\noriginalSourceFile: ${originalSourceFile?.name}\n"
    }
}
