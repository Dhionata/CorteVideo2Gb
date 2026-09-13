package data.streams

import data.command.CommandRunner
import kotlinx.serialization.json.*
import org.slf4j.LoggerFactory
import java.io.File
import java.util.*

/**
 * FFprobe-based implementation for extracting stream information.
 *
 * This class extends [StreamsDefault] and uses the `ffprobe` command-line tool with JSON output
 * to gather detailed metadata about the media file and its streams.
 *
 * @property commandRunner Service used to execute the external ffprobe command.
 */
class FfprobeStreams(commandRunner: CommandRunner) : StreamsDefault(commandRunner) {
    companion object {
        private val logger = LoggerFactory.getLogger(FfprobeStreams::class.java)
    }

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        logger.info("Getting streams info for ${file.name} using ffprobe.")
        val command = arrayOf(
            "ffprobe", "-loglevel", "0", "-print_format", "json", "-show_streams", file.path
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

    override fun getFrameLevelHdrMetadata(file: File): List<String> {
        logger.info("Analyzing frame-level HDR metadata for ${file.name} using ffprobe.")
        val command = arrayOf(
            "ffprobe",
            "-v", "error",
            "-select_streams", "v:0",
            "-show_frames",
            "-read_intervals", "%+#5",
            "-print_format", "json",
            file.absolutePath,
        )

        return try {
            val output = executeCommand(command)
            val json = Json { ignoreUnknownKeys = true }
            val root = json.parseToJsonElement(output)
            val values = collectStrings(root).map { it.lowercase(Locale.ROOT) }
            buildList {
                if (values.any { it.contains("dovi") || it.contains("dolby vision") }) {
                    add("Dolby Vision")
                }
                if (values.any { it.contains("hdr10+") || it.contains("smpte st 2094") }) {
                    add("HDR10+")
                }
                if (values.any { it.contains("mastering display metadata") }) {
                    add("Mastering Display Metadata")
                }
                if (values.any { it.contains("content light level metadata") }) {
                    add("Content Light Level Metadata")
                }
            }
        } catch (e: Exception) {
            logger.warn("Error analyzing frame-level HDR metadata: {}", e.message)
            emptyList()
        }
    }

    private fun collectStrings(element: JsonElement): List<String> {
        return when (element) {
            is JsonObject -> element.values.flatMap(::collectStrings)
            is JsonArray -> element.flatMap(::collectStrings)
            is JsonPrimitive -> listOfNotNull(element.contentOrNull)
        }
    }
}
