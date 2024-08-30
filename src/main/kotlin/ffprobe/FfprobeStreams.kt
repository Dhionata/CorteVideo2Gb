package ffprobe

import com.google.gson.JsonElement
import com.google.gson.JsonParser
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfprobeStreams : Streams {
    private val logger = Logger.getLogger(this.javaClass.name)

    private val supportedAudioCodecs = listOf(
        "aac",        // Advanced Audio Codec
        "mp3",        // MPEG-1 Audio Layer 3
        "ac3",        // Dolby Digital
        "eac3",       // Dolby Digital Plus
        "alac",       // Apple Lossless Audio Codec
        "opus",       // Opus
        "mp2",        // MPEG Layer II Audio
        "pcm_s16le",  // PCM Signed 16-bit Little Endian
        "pcm_s24le",  // PCM Signed 24-bit Little Endian
        "amr_nb",     // Adaptive Multi-Rate Narrow Band
        "amr_wb",     // Adaptive Multi-Rate Wide Band
        "flac",       // Free Lossless Audio Codec
        "dts",        // Digital Theater Systems
    )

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
        val streamsArray = jsonObject.getAsJsonArray("streams")

        val streams = mutableListOf<Map<String, String>>()
        for (streamElement in streamsArray) {
            val stream = flattenJson(streamElement.asJsonObject)
            streams.add(stream)
        }

        return streams
    }

    override fun getDuration(file: File): Double {
        return getVideoStream(file)["duration"]?.toDoubleOrNull() ?: 0.0
    }

    override fun getAudioStreams(file: File): List<Map<String, String>> {
        return getStreamsInfo(file).filter { it["codec_type"] == "audio" }
    }

    override fun getVideoStream(file: File): Map<String, String> {
        return getStreamsInfo(file).first { it["codec_type"] == "video" }
    }

    override fun getVideoBitrate(file: File): Int {
        return getVideoStream(file)["bit_rate"]?.toInt() ?: 0
    }

    override fun getTotalVideoDuration(files: List<File>): Double {
        return files.sumOf { getDuration(it) }
    }

    override fun getUnsupportedAudioStreams(file: File): List<Pair<Int, Map<String, String>>> {
        val allAudioStreams = getAudioStreams(file)
        return allAudioStreams.filter { stream ->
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
