package data.streams

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import data.segment.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class FfprobeStreams : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "ffprobe", "-loglevel", "0", "-print_format", "json", "-show_streams", file.absolutePath
        )
        logger.info("command: ${command.joinToString(" ")}")

        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val jsonOutput = process.inputStream.bufferedReader().readText()
        logger.info("JsonOutput: $jsonOutput")

        val exitCode = process.waitFor()
        logger.info("exitCode: $exitCode")

        if (exitCode != 0) {
            logger.info("${process.errorStream}")
            throw RuntimeException("FFprobe failed with exit code: $exitCode")
        }

        val jsonObject = JsonParser.parseString(jsonOutput).asJsonObject
        val streams = mutableListOf<Map<String, String>>()

        jsonObject.getAsJsonArray("streams").forEach {
            val stream = flattenJson(it.asJsonObject)
            logger.fine("stream.add($stream)")
            streams.add(stream)
        }

        return streams
    }

    override fun getAudioStreams(file: File): List<Map<String, String>> {
        return getStreamsInfo(file).filter { it["codec_type"] == "audio" }
    }

    override fun getVideoStream(file: File): Map<String, String> {
        return getStreamsInfo(file).first { it["codec_type"] == "video" }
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
            val codecName = stream["codec_name"] ?: ""
            !supportedAudioCodecs.contains(codecName)
        }.map { stream ->
            val index = stream["index"]?.toIntOrNull() ?: -1
            Pair(index, stream)
        }.filter { it.first >= 0 }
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
