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
        private val logger: Logger = Logger.getLogger(this.javaClass.name)

        /**
         * Creates a list of AudioStream instances from a file.
         * Uses FFProbestreams and Mediainfostreams implementations by default.
         */
        fun fromFile(
            file: File,
            providers: Set<Streams> = setOf(FfprobeStreams(), MediainfoStreams()),
        ): List<AudioStream> {
            val audioMaps = providers.flatMap { streamsImpl ->
                streamsImpl.getAudioStreams(file)
            }
            if (audioMaps.isEmpty()) {
                throw RuntimeException("No audio stream found for the file $file")
            }

            val groupedMaps = audioMaps.groupBy { audioStream ->
                audioStream.index ?: error("Index not found in the map")
            }
            return groupedMaps.values.map { streams -> createFromProviders(streams, file) }
        }

        private fun createFromProviders(audioStreamsFromProviders: List<AudioStream>, originalFile: File): SimplifiedAudioStream {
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
                logger.warning("Stream created without an index from original file ${originalFile.name}. Streams inspected: $audioStreamsFromProviders")
            }

            return merged
        }

        /**
         * Merges a property value from a list of AudioStream instances.
         * It selects the first non-null value encountered when iterating through the list.
         * Logs a warning if different streams provide conflicting non-null values for the property.
         *
         * @param propertyName The name of the property being merged (for logging purposes).
         * @param streams The list of AudioStream instances (e.g., from different parsers for the same logical stream).
         * @param valueAccessor A function reference (lambda) to get the specific property's value from an AudioStream instance.
         * @return The first non-null value found, or null if all instances have a null value for this property.
         */
        private fun mergeProperty(
            propertyName: String,
            streams: List<AudioStream>,
            valueAccessor: (AudioStream) -> String?,
        ): String? {
            var firstFoundValue: String? = null
            val allFoundValues = mutableSetOf<String>()

            for (stream in streams) {
                val candidate = valueAccessor(stream)
                if (candidate != null && candidate.isNotBlank()) {
                    allFoundValues.add(candidate)

                    if (firstFoundValue == null) {
                        firstFoundValue = candidate
                    }
                }
            }

            if (allFoundValues.size > 1) {
                logger.warning(
                    "Difference found for property '$propertyName'. Values found: ${
                        allFoundValues.joinToString(
                            "', '", "'", "'"
                        )
                    }. Selected value (first found): '$firstFoundValue'. In streams: $streams"
                )
            }

            return firstFoundValue
        }
    }


    override fun toString(): String {
        return "\n-- AudioStream --\nindex: $index\nlanguage: $language\ncodec: $codec\nsampleRate: $sampleRate\nchannels: $channels\nbitrate: $bitrate\ntitle: $title\noriginalSourceFile: ${originalSourceFile?.name}\n"
    }
}
