package data.streams

import java.io.File

class FfprobeStreams : StreamsDefault() {

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "ffprobe", "-loglevel", "0", "-print_format", "json", "-show_streams", file.absolutePath
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

}
