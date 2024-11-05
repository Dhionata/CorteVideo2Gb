package ffmpeg

import data.CommandRunnerImp
import data.FileUtilitiesDefault
import ffprobe.FfprobeStreams
import interfaces.Codecs
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.Streams
import interfaces.VideoCodec
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.io.File

class FfmpegVideoCodec(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val streams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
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

        val audioStreams = streams.getAudioStreams(videoFile)

        val command = buildList<String> {
            add("ffmpeg")
            add("-i")
            add(videoFile.absolutePath)

            flacFiles.forEach { addAll(listOf("-i", it.absolutePath)) }

            add("-map")
            add("0:v")

            audioStreams.forEachIndexed { index, stream ->
                val inputIndex = if (index < flacFiles.size) index + 1 else 0
                val streamSpecifier = if (inputIndex == 0) "0:${stream["index"]}" else "${inputIndex}:a"
                addAll(listOf("-map", streamSpecifier))

                listOf(
                    "language=${stream["tags.language"] ?: ""}",
                    "title=${stream["tags.title"] ?: ""}"
                ).forEach { metadata ->
                    addAll(listOf("-metadata:s:a:$index", metadata))
                }
            }

            addAll(
                listOf(
                    "-c:v", selectedCodec,
                    "-b:v", "$videoBitrate",
                    "-preset", "slow"
                )
            )

            audioStreams.indices.forEach { index ->
                addAll(listOf("-c:a:$index", "copy"))
            }

            add("-sn")
            add(outputFile.absolutePath)
        }

        commandRunner.runCommand(command.toTypedArray(), streams.getDuration(videoFile))
        return outputFile
    }
}
