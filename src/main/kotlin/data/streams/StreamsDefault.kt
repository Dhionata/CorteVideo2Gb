package data.streams


import com.google.gson.JsonElement
import com.google.gson.JsonParser
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.segment.TimeCalculator
import data.streams.audio.SimplifiedAudioStream
import java.io.File
import java.util.logging.Logger

abstract class StreamsDefault : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    abstract override fun getStreamsInfo(file: File): List<Map<String, String>>

    protected fun executeCommand(command: Array<String>, commandRunner: CommandRunner = CommandRunnerDefault()): String {
        logger.info("command: ${command.joinToString(" ")}")

        val pair = commandRunner.runCommand(command)
        logger.info("JsonOutput: ${pair.second}")

        logger.info("exitCode: ${pair.first}")

        if (pair.first != 0) {
            logger.severe("Process failed with exit code: ${pair.first}")
            throw RuntimeException("${command[0]} failed with exit code: ${pair.first}")
        }

        return pair.second
    }

    protected fun parseStreams(jsonOutput: String): List<Map<String, String>> {
        val jsonObject = JsonParser.parseString(jsonOutput).asJsonObject
        val streams = mutableListOf<Map<String, String>>()

        val media = jsonObject.getAsJsonObject("media")
        val tracks = media?.getAsJsonArray("track") ?: jsonObject.getAsJsonArray("streams")

        tracks.forEach { trackElement ->
            val trackObject = trackElement.asJsonObject
            val trackMap = flattenJson(trackObject)
            logger.finest("stream.add($trackMap)")
            streams.add(trackMap)
        }

        return streams.also { logger.fine(it.joinToString(" ")) }
    }

    override fun getAudioStreams(file: File): List<Map<String, String>> {
        val streamsInfo = getStreamsInfo(file)
        val audioStreams = streamsInfo.filter { it["codec_type"] == "audio" || it["@type"] == "Audio" }.also {
            logger.info("audioStreams: ${it.joinToString(" ")}")
        }
        return audioStreams
    }

    override fun getVideoStream(file: File): Map<String, String> {
        val streamsInfo = getStreamsInfo(file)
        val videoStream = streamsInfo.first { it["codec_type"] == "video" || it["@type"] == "Video" }.also {
            logger.info("videoStream: $it")
        }
        return videoStream
    }

    override fun getVideoDurationInSeconds(file: File, timeCalculator: TimeCalculator): Double {
        val videoStream = getVideoStream(file)
        val duration = videoStream["tags.DURATION-eng"] ?: videoStream["duration"] ?: videoStream["Duration"] ?: "0.0"

        return if (duration.contains(":")) {
            timeCalculator.parseTimeToSeconds(duration)
        } else {
            duration.toDouble()
        }.also {
            logger.info("duration: $duration")
        }
    }

    override fun getVideoBitRate(file: File): Int {
        val simplifiedAudioStream = SimplifiedAudioStream(getVideoStream(file))

        return (simplifiedAudioStream.bitrate?.toInt() ?: 0).also {
            logger.info("video bitrate: $it for $file")
        }
    }

    override fun getTotalVideoDurationFromList(files: List<File>): Double {
        return files.sumOf { getVideoDurationInSeconds(it) }
    }

    override fun getUnsupportedAudioStreams(file: File): List<Pair<Int, Map<String, String>>> {
        return getAudioStreams(file).filter { stream ->
            val simplifiedAudioStream = SimplifiedAudioStream(stream)
            !supportedAudioCodecs.contains(simplifiedAudioStream.codec)
        }.map { stream ->
            val simplifiedAudioStream = SimplifiedAudioStream(stream)
            val index = simplifiedAudioStream.index?.toIntOrNull() ?: -1
            Pair(index, stream)
        }.filter { it.first >= 0 }.also {
            logger.fine(it.joinToString(" "))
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

    override fun getTotalFrames(file: File): Long {
        val videoStream = getVideoStream(file)
        return videoStream["nb_frames"]?.toLong() ?: videoStream["FrameCount"]?.toLong() ?: 0L
    }

    override fun getVideoFps(file: File): Double {
        val videoStream = getVideoStream(file)
        val frameRate = videoStream["r_frame_rate"] ?: videoStream["avg_frame_rate"] ?: videoStream["FrameRate"] ?: "0/0"
        return if (frameRate.contains("/")) {
            val (num, den) = frameRate.split("/").map { it.toDouble() }
            num / den
        } else {
            frameRate.toDouble()
        }
    }
}
