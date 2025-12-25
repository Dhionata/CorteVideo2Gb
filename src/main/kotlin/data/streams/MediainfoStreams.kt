package data.streams

import data.command.CommandRunner
import java.io.File
import org.slf4j.LoggerFactory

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

        return parseStreams(jsonOutput)
    }

}
