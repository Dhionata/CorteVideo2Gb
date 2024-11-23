package data.streams


import com.google.gson.JsonElement
import data.segment.SegmentTimeCalculator
import data.streams.audio.SimplifiedAudioStream
import java.io.File
import java.util.logging.Logger

abstract class StreamsDefault : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    abstract override fun getStreamsInfo(file: File): List<Map<String, String>>

    override fun getAudioStreams(file: File): List<Map<String, String>> {
        return getStreamsInfo(file).filter { it["codec_type"] == "audio" }
    }

    override fun getVideoStream(file: File): Map<String, String> {
        return getStreamsInfo(file).first { it["codec_type"] == "video" }
    }

    abstract override fun getVideoDuration(file: File, segmentTimeCalculator: SegmentTimeCalculator): Double

    override fun getVideoBitRate(file: File): Int {
        val simplifiedAudioStream = SimplifiedAudioStream(getVideoStream(file))

        return (simplifiedAudioStream.bitrate?.toInt() ?: 0).also {
            logger.info("video bitrate: $it for $file")
        }
    }

    override fun getTotalVideoDurationFromList(files: List<File>): Double {
        return files.sumOf { getVideoDuration(it) }
    }

    abstract override fun getUnsupportedAudioStreams(file: File): List<Pair<Int, Map<String, String>>>

    internal fun flattenJson(element: JsonElement, parentKey: String = ""): Map<String, String> {
        val map = mutableMapOf<String, String>()

        if (element.isJsonObject) {
            element.asJsonObject.entrySet().forEach { (key, value) ->
                val fullKey = if (parentKey.isEmpty()) key else "$parentKey.$key"
                map.putAll(flattenJson(value, fullKey))
            }
        } else if (element.isJsonArray) {
            element.asJsonArray.forEachIndexed { index, jsonElement ->
                val fullKey = "$parentKey[$index]"
                map.putAll(flattenJson(jsonElement, fullKey))
            }
        } else {
            map[parentKey] = element.asString
        }

        return map
    }
}
