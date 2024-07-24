package ffprobe

import com.google.gson.JsonParser
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfprobeStreams : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "ffprobe",
            "-loglevel", "0",
            "-print_format", "json",
            "-show_streams",
            file.absolutePath
        )
        logger.info("command: ${command.joinToString(" ")}")

        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val jsonOutput = process.inputStream.bufferedReader().readText()
        logger.info("JsonOutput: $jsonOutput")

        val exitCode = process.waitFor()
        logger.info("exitCode: $exitCode")
        if (exitCode != 0) {
            throw RuntimeException("FFprobe failed with exit code: $exitCode")
        }

        val jsonObject = JsonParser.parseString(jsonOutput).asJsonObject
        val streamsArray = jsonObject.getAsJsonArray("streams")

        val streams = mutableListOf<Map<String, String>>()
        for (streamElement in streamsArray) {
            val stream = streamElement.asJsonObject
            val streamMap = mutableMapOf<String, String>()
            streamMap["index"] = stream.get("index").asString
            streamMap["codec_type"] = stream.get("codec_type").asString
            streamMap["codec_name"] = stream.get("codec_name").asString
            streamMap["sample_rate"] = stream.get("sample_rate")?.asString ?: "Unknown"
            streamMap["channels"] = stream.get("channels")?.asString ?: "Unknown"
            streamMap["bit_rate"] = stream.get("bit_rate")?.asString ?: "Unknown"
            streamMap["language"] = stream.getAsJsonObject("tags")?.get("language")?.asString ?: "Unknown"
            streamMap["duration"] = stream.getAsJsonObject("tags")?.get("DURATION-eng")?.asString ?: "Unknown"
            streamMap["title"] = stream.getAsJsonObject("tags")?.get("title")?.asString ?: "Unknown"
            streams.add(streamMap)
        }

        return streams.also { logger.info(it.joinToString("\n")) }
    }

    override fun getDuration(file: File): Double {
        val streams = getStreamsInfo(file)
        return streams.firstOrNull { it["codec_type"] == "video" }?.get("duration")?.toDoubleOrNull() ?: 0.0
    }

    override fun getTrueHDStreams(file: File): List<Pair<Int, Map<String, String>>> {
        val allStreams = getStreamsInfo(file)
        return allStreams
            .filter { it["codec_name"] == "truehd" && it["codec_type"] == "audio" }
            .map { stream ->
                val index = stream["index"]?.toIntOrNull() ?: -1
                Pair(index, stream)
            }
            .filter { it.first >= 0 }
    }

    // Na sua classe FfprobeStreams
    override fun getAudioStreamIndexes(file: File): List<Int> {
        return getStreamsInfo(file)
            .filter { it["codec_type"] == "audio" }
            .map { it["index"]?.toIntOrNull() ?: -1 } // Retorna -1 se o índice não for um inteiro válido
            .filter { it >= 0 } // Remove índices inválidos
    }
}
