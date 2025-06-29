package data.streams

import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.logging.Logger

class MediainfoStreams(timeCalculator: TimeCalculator) : StreamsDefault(timeCalculator) {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        logger.info("Getting streams info for ${file.name} using mediainfo.")
        val command = arrayOf(
            "mediainfo", "--Output=JSON", file.path
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

}
