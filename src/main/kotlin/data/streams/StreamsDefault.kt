package data.streams


import com.google.gson.JsonElement
import com.google.gson.JsonParser
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import data.timeCalculator.TimeCalculator
import java.io.File
import org.slf4j.LoggerFactory

abstract class StreamsDefault(private val timeCalculator: TimeCalculator) : Streams {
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

        logger.error("Process exit code: $exitCode")
        if (exitCode != 0) {
            throw RuntimeException("${command[0]} failed with exit code: $exitCode")
        } else {
            logger.info(output)
        }

        logger.info("Command executed successfully.")
        return output
    }

    protected fun parseStreams(jsonOutput: String): List<Map<String, String>> {
        logger.info("Parsing streams from JSON output.")
        val jsonObject = JsonParser.parseString(jsonOutput).asJsonObject
        val streams = mutableListOf<Map<String, String>>()

        val media = jsonObject.getAsJsonObject("media")
        val tracks = media?.getAsJsonArray("track") ?: jsonObject.getAsJsonArray("streams")

        tracks.forEach { trackElement ->
            val trackObject = trackElement.asJsonObject
            val trackMap = flattenJson(trackObject)
            streams.add(trackMap)
        }

        logger.info("Found and parsed ${streams.size} streams.")
        return streams
    }

    override fun getAudioStreams(file: File): List<AudioStream> {
        logger.info("Getting all audio streams for ${file.name}.")
        val streamsInfo = getStreamsInfo(file)
        val audioStreams = streamsInfo.filter { it["codec_type"] == "audio" || it["@type"] == "Audio" }
        val simplifiedAudioStreams = mutableListOf<AudioStream>()

        audioStreams.forEach {
            simplifiedAudioStreams.add(SimplifiedAudioStream(it, file))
        }

        logger.info("Found ${simplifiedAudioStreams.size} audio streams in ${file.name}.")
        return simplifiedAudioStreams
    }

    override fun getVideoStream(file: File): Map<String, String> {
        logger.info("Getting video stream for ${file.name}.")
        val streamsInfo = getStreamsInfo(file)

        return try {
            val videoStream = streamsInfo.first { it["codec_type"] == "video" || it["@type"] == "Video" }
            logger.info("Video stream found for ${file.name}.")
            videoStream
        } catch (e: NoSuchElementException) {
            logger.error("No video stream found for ${file.name}.", e)
            throw e
        }
    }

    override fun getVideoStreamDurationInSeconds(file: File): Double {
        logger.info("Getting video stream duration for ${file.name}.")
        val videoStream = getVideoStream(file)
        val duration = videoStream["tags.DURATION-eng"] ?: videoStream["duration"] ?: videoStream["Duration"] ?: videoStream["tags.DURATION"] ?: "0.0"

        logger.info("Found duration string: '$duration' for ${file.name}.")

        return try {
            if (duration.contains(":")) {
                timeCalculator.parseTimeToSeconds(duration)
            } else {
                duration.toDoubleOrNull() ?: 0.0
            }
        } catch (e: Exception) {
            logger.warn("Could not parse duration string '$duration' for ${file.name}. Defaulting to 0.0. Error: ${e.message}", e)
            0.0
        }.also {
            logger.info("Parsed video duration for ${file.name}: $it seconds.")
        }
    }

    override fun getUnsupportedAudioStreams(file: File): List<AudioStream> {
        logger.info("Checking for unsupported audio streams in ${file.name}.")
        return getAudioStreams(file).filter { audioStream ->
            !supportedAudioCodecs.contains(audioStream.codec)
        }.filter { audioStream ->
            val index = audioStream.index?.toIntOrNull()
            index != null && index >= 0
        }.also {
            logger.info("Found ${it.size} unsupported audio streams in ${file.name}.")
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
