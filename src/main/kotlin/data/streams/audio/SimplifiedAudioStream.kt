// Kotlin
package data.streams.audio

import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import java.io.File
import java.util.logging.Logger

class SimplifiedAudioStream(
    override var index: String? = null,
    override var language: String? = null,
    override var codec: String? = null,
    override var sampleRate: String? = null,
    override var channels: String? = null,
    override var bitrate: String? = null,
    override var title: String? = null,
) : AudioStream {

    constructor(streamMap: Map<String, String>) : this() {
        applyValues(defaultSelectedStream(streamMap))
    }

    private fun applyValues(other: SimplifiedAudioStream) {
        index = other.index
        language = other.language
        codec = other.codec
        sampleRate = other.sampleRate
        channels = other.channels
        bitrate = other.bitrate
        title = other.title
    }

    private fun defaultSelectedStream(streamMap: Map<String, String>): SimplifiedAudioStream {
        return SimplifiedAudioStream(
            streamMap["index"] ?: streamMap["@typeorder"],
            streamMap["language"] ?: streamMap["tags.language"] ?: streamMap["Language"],
            streamMap["codec_name"] ?: streamMap["codec_long_name"] ?: streamMap["Format"] ?: streamMap["codec_tag_string"],
            streamMap["sample_rate"] ?: streamMap["SamplingRate"],
            streamMap["channels"] ?: streamMap["Channels"],
            streamMap["bit_rate"] ?: streamMap["tags.BPS"] ?: streamMap["tags.BPS-eng"] ?: streamMap["BitRate"] ?: streamMap["ts_packetsize"],
            streamMap["Title"] ?: streamMap["Format_Commercial_IfAny"] ?: streamMap["profile"]
        )
    }

    companion object {
        private val logger: Logger = Logger.getLogger(this.javaClass.name)

        /**
         * Creates a list of AudioStream instances from a file.
         * Uses FFProbestreams and Mediainfostreams implementations by default.
         */
        fun fromFile(
            file: File,
            providers: List<Streams> = listOf(FfprobeStreams(), MediainfoStreams()),
        ): List<AudioStream> {
            val audioMaps = providers.flatMap { streamsImpl ->
                streamsImpl.getAudioStreams(file)
            }
            if (audioMaps.isEmpty()) {
                throw RuntimeException("Nenhum stream de áudio encontrado para o arquivo $file")
            }

            val groupedMaps = audioMaps.groupBy { map ->
                map["index"] ?: map["@typeorder"] ?: error("Index not found in the map")
            }
            return groupedMaps.values.map { maps -> createFromProviders(maps) }
        }

        private fun createFromProviders(maps: List<Map<String, String>>): SimplifiedAudioStream {
            val merged = SimplifiedAudioStream()
            merged.index = mergeProperty("index", maps, listOf("index", "@typeorder"))
            merged.language = mergeProperty("language", maps, listOf("language", "tags.language", "Language"))
            merged.codec = mergeProperty("codec", maps, listOf("codec_name", "codec_long_name", "Format", "codec_tag_string"))
            merged.sampleRate = mergeProperty("sampleRate", maps, listOf("sample_rate", "SamplingRate"))
            merged.channels = mergeProperty("channels", maps, listOf("channels", "Channels"))
            merged.bitrate = mergeProperty("bitrate", maps, listOf("bit_rate", "tags.BPS", "tags.BPS-eng", "BitRate", "ts_packetsize"))
            merged.title = mergeProperty("title", maps, listOf("Title", "Format_Commercial_IfAny", "profile"))
            return merged
        }

        private fun mergeProperty(propertyName: String, maps: List<Map<String, String>>, keys: List<String>): String? {
            var value: String? = null
            maps.forEach { map ->
                keys.forEach { key ->
                    val candidate = map[key]
                    if (candidate != null) {
                        if (value != null && value != candidate) {
                            logger.warning("Difference found on the property \\`${propertyName}\\`: '$value' vs '$candidate'")
                        } else if (value == null) {
                            value = candidate
                        }
                    }
                }
            }
            return value
        }
    }
}
