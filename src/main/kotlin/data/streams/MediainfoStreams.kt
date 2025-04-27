package data.streams

import data.timeCalculator.TimeCalculator
import java.io.File

class MediainfoStreams(timeCalculator: TimeCalculator) : StreamsDefault(timeCalculator) {

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "mediainfo", "--Output=JSON", file.path
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

}
