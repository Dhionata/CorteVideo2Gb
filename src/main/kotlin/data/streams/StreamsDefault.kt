package data.streams

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.subtitle.SubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.streams.video.VideoStream
import java.io.File
import java.io.StringReader
import org.slf4j.LoggerFactory

abstract class StreamsDefault : Streams {
    companion object {
        private val logger = LoggerFactory.getLogger(StreamsDefault::class.java)
    }

    abstract override fun getStreamsInfo(file: File): List<Map<String, String>>

    protected fun executeCommand(command: Array<String>): String {
        logger.info("Executing command: ${command.joinToString(" ")}")
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        reader.forEachLine {
            outputStringBuilder.append(it).append("\n")
        }

        val exitCode = process.waitFor()
        val output = outputStringBuilder.toString().trim()

        logger.info("Process exit code: $exitCode")
        if (exitCode != 0) {
            logger.error("${command[0]} failed. Full output:\n$output")
            throw RuntimeException("${command[0]} failed with exit code: $exitCode")
        }

        logger.info("Command executed successfully.")
        return output
    }

    protected fun parseStreams(jsonOutput: String): List<Map<String, String>> {
        logger.info("Parsing streams from JSON output.")
        if (jsonOutput.isBlank()) {
            logger.warn("JSON output is empty. Cannot parse streams.")
            return emptyList()
        }

        val reader = JsonReader(StringReader(jsonOutput))
        val jsonElement = JsonParser.parseReader(reader)

        val jsonObject = jsonElement.asJsonObject
        val streams = mutableListOf<Map<String, String>>()

        val tracks = jsonObject.getAsJsonObject("media")?.getAsJsonArray("track") ?: jsonObject.getAsJsonArray("streams")

        tracks?.forEach {
            if (it.isJsonObject) {
                val trackObject = it.asJsonObject
                val trackMap = flattenJson(trackObject)
                streams.add(trackMap)
            }
        }

        logger.info("Found and parsed ${streams.size} streams.")
        return streams
    }

    override fun getVideoStreams(file: File): List<VideoStream> {
        logger.info("Getting all video streams for ${file.name}.")
        val streamsInfo = getStreamsInfo(file)
        val videoStreamMaps = streamsInfo.filter { it["codec_type"] == "video" || it["@type"] == "Video" }
        return videoStreamMaps.map { SimplifiedVideoStream(it, file) }.also {
            logger.info("Found ${it.size} video streams in ${file.name}.")
        }
    }

    override fun getSubtitleStreams(file: File): List<SubtitleStream> {
        logger.info("Getting all subtitle streams for ${file.name}.")
        val streamsInfo = getStreamsInfo(file)
        val subtitleStreamMaps = streamsInfo.filter { it["codec_type"] == "subtitle" || it["@type"] == "Text" }
        return subtitleStreamMaps.map { SimplifiedSubtitleStream(it, file) }.also {
            logger.info("Found ${it.size} subtitle streams in ${file.name}.")
        }
    }

    override fun getAudioStreams(file: File): List<AudioStream> {
        logger.info("Getting all audio streams for ${file.name}.")
        val streamsInfo = getStreamsInfo(file)
        val audioStreamMaps = streamsInfo.filter { it["codec_type"] == "audio" || it["@type"] == "Audio" }
        return audioStreamMaps.map { SimplifiedAudioStream(it, file) }.also {
            logger.info("Found ${it.size} audio streams in ${file.name}.")
        }
    }

    override fun getUnsupportedAudioStreams(file: File): List<AudioStream> {
        logger.info("Checking for unsupported audio streams in ${file.name}.")
        return getAudioStreams(file).filter {
            it.codec != null && !supportedAudioCodecs.contains(it.codec)
        }.also {
            logger.info("Found ${it.size} unsupported audio streams in ${file.name}.")
        }
    }

    private fun flattenJson(element: JsonElement, parentKey: String = ""): Map<String, String> {
        val map = mutableMapOf<String, String>()

        when {
            element.isJsonObject -> {
                element.asJsonObject.entrySet().forEach { (key, value) ->
                    val fullKey = if (parentKey.isEmpty()) key else "$parentKey.$key"
                    map.putAll(flattenJson(value, fullKey))
                }
            }

            element.isJsonArray -> {
                element.asJsonArray.forEachIndexed { index, jsonElement ->
                    val fullKey = "$parentKey[$index]"
                    map.putAll(flattenJson(jsonElement, fullKey))
                }
            }

            element.isJsonNull -> {
            }

            else -> { // It's a JsonPrimitive
                map[parentKey] = element.asString
            }
        }

        return map
    }
}
