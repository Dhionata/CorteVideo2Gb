package ffmpeg

import data.CommandRunnerImp
import data.FileUtilities
import ffprobe.FfprobeStreams
import interfaces.Codecs
import interfaces.CommandRunner
import interfaces.Streams
import interfaces.VideoCodec
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.io.File

class FfmpegVideoCodec(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val streams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilities(),
    private val codecs: Codecs = FfmpegVideoCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier()
) : VideoCodec {

    override fun buildAndRunCommand(videoFile: File, flacFiles: List<File>): File {
        val videoBitrate = streams.getVideoBitrate(videoFile)
        val availableCodecs = codecs.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_processed.mp4")
        ).also { it.deleteOnExit() }

        val command = mutableListOf<String>().apply {
            add("ffmpeg")
            add("-i")
            add(videoFile.absolutePath)

            flacFiles.forEachIndexed { index, file ->
                add("-i")
                add(file.absolutePath)
            }

            add("-map")
            add("0:v")

            val audioStreams = streams.getAudioStreams(videoFile)
            audioStreams.forEachIndexed { index, stream ->
                add("-map")
                if (index < flacFiles.size) {
                    add("${index + 1}:a")
                } else {
                    add("0:${stream["index"]}")
                }
                val language = stream["tags.language"] ?: ""
                val title = stream["tags.title"] ?: ""
                add("-metadata:s:a:$index")
                add("language=$language")
                add("-metadata:s:a:$index")
                add("title=$title")
            }

            add("-c:v")
            add(selectedCodec)
            add("-b:v")
            add("$videoBitrate")
            add("-preset")
            add("slow")

            audioStreams.forEachIndexed { index, _ ->
                add("-c:a:$index")
                add("copy")
            }

            add("-sn")

            add(outputFile.absolutePath)
        }

        commandRunner.runCommand(command.toTypedArray(), streams.getDuration(videoFile))
        return outputFile
    }
}
