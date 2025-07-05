package data.streams

import data.timeCalculator.TimeCalculator
import org.slf4j.LoggerFactory
import java.io.File

class FfprobeStreams(timeCalculator: TimeCalculator) : StreamsDefault(timeCalculator) {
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
