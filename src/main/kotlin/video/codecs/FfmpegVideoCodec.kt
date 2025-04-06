package video.codecs

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import java.io.File

class FfmpegVideoCodec(
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) : VideoCodec {

    override fun reencode(videoFile: File, flacFiles: Set<File>, audioStreamToFlac: AudioStreamToFlac): File {
        val availableCodecs = codecs.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_processed.mp4")
        ).also { it.deleteOnExit() }

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-i")
        command.add(videoFile.path)

        flacFiles.forEach { command.addAll(listOf("-i", it.path)) }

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

        command.add("-map_metadata")
        command.add("0")

        command.add("-sn")
        command.add(outputFile.path)

        commandRunner.runCommand(command.toTypedArray())
        return outputFile
    }
}
