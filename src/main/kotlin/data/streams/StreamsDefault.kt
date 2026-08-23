package data.streams

import data.command.CommandRunner
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.subtitle.SubtitleStream
import data.streams.video.SimplifiedVideoStream
import data.streams.video.VideoStream
import kotlinx.serialization.json.*
import org.slf4j.LoggerFactory
import java.io.File

/**
 * An abstract base class providing common functionality for [Streams] implementations.
 *
 * This class handles the execution of external commands that return JSON output, parses
 * that JSON into a flattened map structure, and provides standard implementations for
 * extracting and categorizing specific stream types (video, audio, subtitle) based on
 * the parsed data.
 *
 * @property commandRunner Service used to execute external commands.
 */
abstract class StreamsDefault(private val commandRunner: CommandRunner) : Streams {
    companion object {
        private val logger = LoggerFactory.getLogger(StreamsDefault::class.java)
        private val json = Json { ignoreUnknownKeys = true }
    }

    abstract override fun getStreamsInfo(file: File): List<Map<String, String>>

    protected fun executeCommand(command: Array<String>): String {
        logger.info("Executing command: ${command.joinToString(" ")}")
        val (_, second) = commandRunner.runCommand(command)
        return second
    }

    protected fun parseStreams(jsonOutput: String): List<Map<String, String>> {
        logger.info("Parsing streams from JSON output.")
        if (jsonOutput.isBlank()) {
            logger.warn("JSON output is empty. Cannot parse streams.")
            return emptyList()
        }

        val jsonElement = try {
            json.parseToJsonElement(jsonOutput)
        } catch (e: Exception) {
            logger.error("Failed to parse JSON output: ${e.message}")
            return emptyList()
        }

        if (jsonElement !is JsonObject) {
            logger.warn("Root JSON element is not an object. Cannot parse streams.")
            return emptyList()
        }

        val streams = mutableListOf<Map<String, String>>()
        val media = jsonElement["media"]
        val tracks = if (media is JsonObject) {
            media["track"]?.let { if (it is JsonArray) it else null }
        } else {
            jsonElement["streams"]?.let { if (it is JsonArray) it else null }
        }

        tracks?.forEach {
            if (it is JsonObject) {
                val trackMap = flattenJson(it)
                streams.add(trackMap)
            }
        }

        logger.info("Found and parsed ${streams.size} streams.")
        return streams
    }

    private inline fun <T> getFilteredStreams(
        file: File,
        streamTypeName: String,
        isOfType: (Map<String, String>) -> Boolean,
        crossinline mapToStream: (Map<String, String>) -> T,
    ): List<T> {
        logger.info("Getting all $streamTypeName streams for ${file.name}.")
        val streamsInfo = getStreamsInfo(file)
        val filteredStreamMaps = streamsInfo.filter(isOfType)
        return filteredStreamMaps.map(mapToStream).also {
            logger.info("Found ${it.size} $streamTypeName streams in ${file.name}.")
        }
    }

    override fun getVideoStreams(file: File): List<VideoStream> =
        getFilteredStreams(
            file = file,
            streamTypeName = "video",
            isOfType = { it["codec_type"] == "video" || it["@type"] == "Video" },
            mapToStream = { SimplifiedVideoStream(it, file) }
        )

    override fun getSubtitleStreams(file: File): List<SubtitleStream> =
        getFilteredStreams(
            file = file,
            streamTypeName = "subtitle",
            isOfType = { it["codec_type"] == "subtitle" || it["@type"] == "Text" },
            mapToStream = { SimplifiedSubtitleStream(it, file) }
        )

    override fun getAudioStreams(file: File): List<AudioStream> =
        getFilteredStreams(
            file = file,
            streamTypeName = "audio",
            isOfType = { it["codec_type"] == "audio" || it["@type"] == "Audio" },
            mapToStream = { SimplifiedAudioStream(it, file) }
        )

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

        when (element) {
            is JsonObject -> {
                element.forEach { (key, value) ->
                    val fullKey = if (parentKey.isEmpty()) key else "$parentKey.$key"
                    map.putAll(flattenJson(value, fullKey))
                }
            }

            is JsonArray -> {
                element.forEachIndexed { index, jsonElement ->
                    val fullKey = "$parentKey[$index]"
                    map.putAll(flattenJson(jsonElement, fullKey))
                }
            }

            is JsonNull -> {
            }

            is JsonPrimitive -> {
                map[parentKey] = element.content
            }
        }

        return map
    }
}
