package data.streams

import java.io.File

class MediainfoStreams : StreamsDefault() {

    override fun getStreamsInfo(file: File): List<Map<String, String>> {
        val command = arrayOf(
            "mediainfo", "--Output=JSON", file.absolutePath
        )

        val jsonOutput = executeCommand(command)

        return parseStreams(jsonOutput)
    }

}
