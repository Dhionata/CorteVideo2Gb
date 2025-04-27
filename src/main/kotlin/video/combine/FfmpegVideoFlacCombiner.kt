package video.combine

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import java.io.File

class FfmpegVideoFlacCombiner(
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val audioStreamToFlac: AudioStreamToFlac,
) : VideoFlacCombiner {

    override fun combine(videoFile: File, flacFiles: Set<File>): File {
        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_processed.mp4")
        ).also { it.deleteOnExit() }

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-hide_banner")
        command.add("-i")
        command.add(videoFile.path)

        flacFiles.forEach { command.addAll(listOf("-i", it.path)) }

        command.add("-map")
        command.add("0:s?")

        command.add("-map")
        command.add("0:v")

        val allAudioStreams = audioStreamToFlac.mapToAudioStream(videoFile, command)

        command.add("-c:v")
        command.add(selectedCodec)

        if (selectedCodec.lowercase() == "av1_nvenc") {
            command.add("-cq:v")
            command.add("0")
        }

        command.add("-b:v")
        command.add("0")
        command.add("-preset")
        command.add("slow")

        allAudioStreams.forEach { audioStream ->
            command.add("-c:a:${audioStream.index}")
            command.add("copy")
        }

        command.add("-c:s")
        command.add("mov_text")

        command.add("-map_metadata")
        command.add("0")

        command.add(outputFile.path)

        commandRunner.runCommand(command.toTypedArray())
        return outputFile
    }
}
