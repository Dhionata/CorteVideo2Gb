package data.streams

import data.timeCalculator.TimeCalculator
import java.io.File

class FfprobeStreams(timeCalculator: TimeCalculator) : StreamsDefault(timeCalculator) {

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "ffprobe", "-loglevel", "0", "-print_format", "json", "-show_streams", file.path
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

}
