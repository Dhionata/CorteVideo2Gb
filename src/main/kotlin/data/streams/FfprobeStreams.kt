package data.streams

import data.command.CommandRunner
import java.io.File
import org.slf4j.LoggerFactory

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

}
