package ffprobe

import data.FileUtilities
import interfaces.AudioMerger
import interfaces.CommandRunner
import interfaces.Streams
import ui.interfaces.UserNotifier
import java.io.File
import java.util.logging.Logger

class FfprobeAudioMerger : AudioMerger {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner,
        userNotifier: UserNotifier,
        streamsInfo: Streams,
    ) {
        val streams1 = streamsInfo.getStreamsInfo(file1)
        val streams2 = streamsInfo.getStreamsInfo(file2)

        val videoFile = if (file1.length() >= file2.length()) file1 else file2

        val audioStreams1 = streams1.filter { it["codec_type"] == "audio" }
        val audioStreams2 = streams2.filter { it["codec_type"] == "audio" }

        val selectedAudioStreams = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        val ffmpegCommand = buildFfmpegCommand(videoFile, selectedAudioStreams)
        commandRunner.runCommand(ffmpegCommand, streamsInfo.getDuration(videoFile))
    }

    private fun buildFfmpegCommand(
        videoFile: File,
        selectedAudioStreams: List<Pair<File, Map<String, String>>>,
    ): Array<String> {
        val command = mutableListOf("ffmpeg", "-i", videoFile.absolutePath)

        selectedAudioStreams.forEach { (file, _) ->
            command.add("-i")
            command.add(file.absolutePath)
        }

        command.add("-map")
        command.add("0:v")

        selectedAudioStreams.forEachIndexed { index, (_, stream) ->
            command.add("-map")
            command.add("${index + 1}:${stream["index"]}")
        }

        command.add("-c")
        command.add("copy")
        command.add("-strict")
        command.add("-2")

        val outputFile = FileUtilities().generateUniqueFileName(
            File(videoFile.parent, "${videoFile.nameWithoutExtension} merged.mp4")
        )
        command.add(outputFile.absolutePath)

        return command.toTypedArray().also { logger.info("command: ${it.joinToString("\n")}") }
    }
}
