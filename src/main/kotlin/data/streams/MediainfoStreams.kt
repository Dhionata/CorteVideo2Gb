package data.streams

import data.command.CommandRunner
import java.io.File
import org.slf4j.LoggerFactory

/**
 * Mediainfo-based implementation for extracting stream information.
 *
 * This class extends [StreamsDefault] and uses the `mediainfo` command-line tool with JSON output
 * to gather detailed metadata. It also normalizes some mediainfo-specific output formats
 * (like `StreamOrder`) to match the expected format used throughout the application.
 *
 * @property commandRunner Service used to execute the external mediainfo command.
 */
class MediainfoStreams(commandRunner: CommandRunner) : StreamsDefault(commandRunner) {
    companion object {
        private val logger = LoggerFactory.getLogger(MediainfoStreams::class.java)
    }

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        logger.info("Getting streams info for ${file.name} using mediainfo.")
        val command = arrayOf(
            "mediainfo", "--Output=JSON", file.path
        )

        val jsonOutput = executeCommand(command)

        val streams = parseStreams(jsonOutput)

        return streams.map { streamMap ->
            val newMap = streamMap.toMutableMap()
            val streamOrder = newMap["StreamOrder"]
            if (streamOrder != null && streamOrder.contains("-")) {
                val parts = streamOrder.split("-")
                // Handle cases like "0-1" by taking the last part if it is a digit
                if (parts.isNotEmpty() && parts.last().all { it.isDigit() }) {
                    newMap["StreamOrder"] = parts.last()
                }
            }
            newMap
        }
    }

}
