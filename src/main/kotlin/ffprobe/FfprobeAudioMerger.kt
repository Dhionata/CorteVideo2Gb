package ffprobe

import com.google.gson.JsonParser
import data.FileUtilities
import interfaces.AudioMerger
import interfaces.CommandRunner
import ui.interfaces.UserNotifier
import java.io.File
import java.util.logging.Logger

class FfprobeAudioMerger : AudioMerger {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun merge(file1: File, file2: File, commandRunner: CommandRunner, userNotifier: UserNotifier) {
        val streams1 = getStreamsInfo(file1)
        val streams2 = getStreamsInfo(file2)

        val videoFile = if (file1.length() >= file2.length()) file1 else file2

        val audioStreams1 = streams1.filter { it["codec_type"] == "audio" }
        val audioStreams2 = streams2.filter { it["codec_type"] == "audio" }

        val selectedAudioStreams = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        val ffmpegCommand = buildFfmpegCommand(videoFile, selectedAudioStreams)
        commandRunner.runCommand(ffmpegCommand)
    }

    private fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "ffprobe",
            "-loglevel", "0",
            "-print_format", "json",
            "-show_streams",
            file.absolutePath
        )
        logger.info("command: ${command.joinToString()}")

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
            streams.add(streamMap)
        }

        return streams.also { logger.info(it.joinToString("\n")) }
    }

    private fun buildFfmpegCommand(
        videoFile: File,
        selectedAudioStreams: List<Pair<File, Map<String, String>>>,
    ): Array<String> {
        val command = mutableListOf("ffmpeg", "-i", videoFile.absolutePath)

        selectedAudioStreams.forEach { (file, _) ->
            command.add("-i")
            command.add(file.absolutePath)
        }

        command.add("-map")
        command.add("0:v")

        selectedAudioStreams.forEachIndexed { index, (_, stream) ->
            command.add("-map")
            command.add("${index + 1}:${stream["index"]}")
        }

        command.add("-c")
        command.add("copy")

        val outputFile = FileUtilities().generateUniqueFileName(
            File(videoFile.parent, "${videoFile.nameWithoutExtension} merged.mp4")
        )
        command.add(outputFile.absolutePath)

        return command.toTypedArray().also { logger.info("command: ${it.joinToString("\n")}") }
    }
}
