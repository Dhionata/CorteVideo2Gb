package data.streams

import com.google.gson.JsonParser
import data.segment.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class MediainfoStreams : StreamsDefault() {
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

    override fun getVideoDuration(file: File, segmentTimeCalculator: SegmentTimeCalculator): Double {
        val videoStream = getVideoStream(file)
        val key = videoStream["tags.DURATION-eng"] ?: videoStream["duration"] ?: ""
        return segmentTimeCalculator.extractDurationFromKey(key)
    }

    override fun getUnsupportedAudioStreams(file: File): List<Pair<Int, Map<String, String>>> {
        return getAudioStreams(file).filter { stream ->
            val format = stream["Format"] ?: ""
            !supportedAudioCodecs.contains(format)
        }.mapIndexed { index, stream ->
            Pair(index, stream)
        }
    }

}
