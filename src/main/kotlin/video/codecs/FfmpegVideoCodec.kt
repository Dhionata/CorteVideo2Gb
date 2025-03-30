package video.codecs

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import merge.AudioMerger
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

    override fun reencode(videoFile: File, flacFiles: Set<File>, audioMerger: AudioMerger): File {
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

        val allAudioStreams = audioMerger.convertMapsToCommandForFlacStreams(videoFile, command)

        command.add("-c:v")
        command.add(selectedCodec)

        if (selectedCodec.lowercase() == "av1_nvenc") {
            command.add("-cq:v")
            command.add("0")
            command.add("-b:v")
            command.add("0")
            command.add("-preset")
            command.add("slow")
        } else {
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

        allAudioStreams.forEachIndexed { index, _ ->
            command.add("-map_metadata")
            command.add("${index + 1}")
        }

        command.add("-sn")
        command.add(outputFile.path)

        val streamTime = streamsImplementations.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(videoFile).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(command.toTypedArray(), streamTime)
        return outputFile
    }
}
