package video.codecs

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.SimplifiedAudioStream
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File

class FfmpegVideoCodec(
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val streamsImplementations: Set<Streams> = setOf<Streams>(FfprobeStreams(), MediainfoStreams()),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) : VideoCodec {

    override fun reencode(videoFile: File, flacFiles: List<File>): File {
        val availableCodecs = codecs.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_processed.mp4")
        ).also { it.deleteOnExit() }

        val allAudioStreams = streamsImplementations.firstNotNullOf { streamsImplementations ->
            streamsImplementations.getAudioStreams(videoFile)
        }
        val unsupportedAudioStreams = streamsImplementations.firstNotNullOf { streamsImplementations ->
            streamsImplementations.getUnsupportedAudioStreams(videoFile)
        }

        val streamIndexToFlacFileIndex = unsupportedAudioStreams.mapIndexed { index, (streamIndex, _) ->
            streamIndex to (index + 1)
        }.toMap()

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-i")
        command.add(videoFile.absolutePath)

        flacFiles.forEach { command.addAll(listOf("-i", it.absolutePath)) }

        command.add("-map")
        command.add("0:v")

        allAudioStreams.forEachIndexed { outputAudioIndex, stream ->
            val simplifiedAudioStream = SimplifiedAudioStream(stream)
            val streamIndex = simplifiedAudioStream.index?.toIntOrNull() ?: error("Audio stream index not found")

            val inputSpecifier = if (streamIndexToFlacFileIndex.containsKey(streamIndex)) {
                val inputIndex = streamIndexToFlacFileIndex[streamIndex]!!
                "$inputIndex:a:0"
            } else {
                "0:$streamIndex"
            }
            command.add("-map")
            command.add(inputSpecifier)
        }

        command.add("-c:v")
        command.add(selectedCodec)
        // Se for AV1 NVENC, usamos -cq:v 0 e -b:v 0 para que o encoder opere em modo de qualidade constante
        if (selectedCodec.lowercase() == "av1_nvenc") {
            command.add("-cq:v")
            command.add("0")
            command.add("-b:v")
            command.add("0")
            command.add("-preset")
            command.add("slow")
        } else {
            // Para os demais codecs, usamos o bitrate calculado
            command.add("-b:v")
            command.add("0")
            command.add("-preset")
            command.add("slow")
        }

        allAudioStreams.forEachIndexed { index, _ ->
            command.add("-c:a:$index")
            command.add("copy")
        }

        command.add("-map_metadata")
        command.add("0")

        command.add("-sn")
        command.add(outputFile.absolutePath)

        val streamTime = streamsImplementations.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(videoFile).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(command.toTypedArray(), streamTime)
        return outputFile
    }
}
