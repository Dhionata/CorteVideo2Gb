package data.streams

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import data.segment.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class MediainfoStreams : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "mediainfo", "--Output=JSON", file.absolutePath
        )
        logger.info("command: ${command.joinToString(" ")}")

        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val jsonOutput = process.inputStream.bufferedReader().readText()
        logger.info("JsonOutput: $jsonOutput")

        val exitCode = process.waitFor()
        logger.info("exitCode: $exitCode")

        if (exitCode != 0) {
            logger.severe("MediaInfo failed with exit code: $exitCode")
            throw RuntimeException("MediaInfo failed with exit code: $exitCode")
        }

        val jsonObject = JsonParser.parseString(jsonOutput).asJsonObject
        val streams = mutableListOf<Map<String, String>>()

        val media = jsonObject.getAsJsonObject("media")
        val tracks = media.getAsJsonArray("track")

        tracks.forEach { trackElement ->
            val trackObject = trackElement.asJsonObject
            val trackMap = flattenJson(trackObject)
            streams.add(trackMap)
        }

        return streams
    }

    override fun getAudioStreams(file: File): List<Map<String, String>> {
        return getStreamsInfo(file).filter { it["@type"] == "Audio" }
    }

    override fun getVideoStream(file: File): Map<String, String> {
        return getStreamsInfo(file).first { it["@type"] == "Video" }
    }

    override fun getDuration(file: File, segmentTimeCalculator: SegmentTimeCalculator): Double {
        val videoStream = getVideoStream(file)
        val key = videoStream["tags.DURATION-eng"] ?: videoStream["duration"] ?: ""
        return segmentTimeCalculator.extractDurationFromKey(key)
    }

    override fun getVideoBitRate(file: File): Int {
        val simplifiedAudioStream = SimplifiedAudioStream(getVideoStream(file))

        return (simplifiedAudioStream.bitrate?.toInt() ?: 0).also {
            logger.info("video bitrate: $it for $file")
        }
    }

    override fun getTotalVideoDuration(files: List<File>): Double {
        return files.sumOf { getDuration(it) }
    }

    override fun getUnsupportedAudioStreams(file: File): List<Pair<Int, Map<String, String>>> {
        return getAudioStreams(file).filter { stream ->
            val format = stream["Format"] ?: ""
            !supportedAudioCodecs.contains(format)
        }.mapIndexed { index, stream ->
            Pair(index, stream)
        }
    }

    private fun flattenJson(element: JsonElement, parentKey: String = ""): Map<String, String> {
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
