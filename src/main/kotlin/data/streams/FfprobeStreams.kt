package data.streams

import com.google.gson.JsonParser
import data.segment.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class FfprobeStreams : StreamsDefault() {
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

    override fun getVideoDuration(file: File, segmentTimeCalculator: SegmentTimeCalculator): Double {
        val videoStream = getVideoStream(file)
        val key = videoStream["tags.DURATION-eng"] ?: videoStream["duration"] ?: ""
        return segmentTimeCalculator.extractDurationFromKey(key)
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

}
