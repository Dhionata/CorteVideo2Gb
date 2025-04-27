package data.streams


import com.google.gson.JsonElement
import com.google.gson.JsonParser
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.logging.Logger

abstract class StreamsDefault(private val timeCalculator: TimeCalculator) : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    abstract override fun getStreamsInfo(file: File): List<Map<String, String>>

    protected fun executeCommand(command: Array<String>): String {

        val process = ProcessBuilder(*command).redirectErrorStream(true).start()

        val outputStringBuilder = StringBuilder()
        val reader = process.inputStream.bufferedReader()

        reader.forEachLine {
            outputStringBuilder.append(it).append("\n")
        }

        val exitCode = process.waitFor()
        val output = outputStringBuilder.toString().trim()

        if (exitCode != 0) {
            logger.severe("Process failed with exit code: $exitCode")
            throw RuntimeException("${command[0]} failed with exit code: $exitCode")
        }

        return output
    }

    protected fun parseStreams(jsonOutput: String): List<Map<String, String>> {
        val jsonObject = JsonParser.parseString(jsonOutput).asJsonObject
        val streams = mutableListOf<Map<String, String>>()

        val media = jsonObject.getAsJsonObject("media")
        val tracks = media?.getAsJsonArray("track") ?: jsonObject.getAsJsonArray("streams")

        tracks.forEach { trackElement ->
            val trackObject = trackElement.asJsonObject
            val trackMap = flattenJson(trackObject)
            streams.add(trackMap)
        }

        return streams
    }

    override fun getAudioStreams(file: File): List<AudioStream> {
        val streamsInfo = getStreamsInfo(file)
        val audioStreams = streamsInfo.filter { it["codec_type"] == "audio" || it["@type"] == "Audio" }
        val simplifiedAudioStreams = mutableListOf<AudioStream>()

        audioStreams.forEach {
            simplifiedAudioStreams.add(SimplifiedAudioStream(it, file))
        }

        return simplifiedAudioStreams
    }

    override fun getVideoStream(file: File): Map<String, String> {
        val streamsInfo = getStreamsInfo(file)
        val videoStream = streamsInfo.first { it["codec_type"] == "video" || it["@type"] == "Video" }
        return videoStream
    }

    override fun getVideoStreamDurationInSeconds(file: File): Double {
        val videoStream = getVideoStream(file)
        val duration = videoStream["tags.DURATION-eng"] ?: videoStream["duration"] ?: videoStream["Duration"] ?: videoStream["tags.DURATION"] ?: "0.0"

        return if (duration.contains(":")) {
            timeCalculator.parseTimeToSeconds(duration)
        } else {
            duration.toDouble()
        }.also {
            logger.info("duration: $duration")
        }
    }

    override fun getUnsupportedAudioStreams(file: File): List<AudioStream> {
        return getAudioStreams(file).filter { audioStream ->
            !supportedAudioCodecs.contains(audioStream.codec)
        }.filter { audioStream ->
            val index = audioStream.index?.toIntOrNull()
            index != null && index >= 0
        }.also {
            logger.info(it.joinToString(" "))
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
