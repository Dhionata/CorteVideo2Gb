package merge

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import ui.UserNotifier
import java.io.File

class FfprobeAudioMerger : AudioMerger {

    override fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner,
        userNotifier: UserNotifier,
        setStreams: Set<Streams>,
        audioStreamToFlac: AudioStreamToFlac,
    ) {
        val videoFile = userNotifier.selectVideoStream(file1, file2)

        val audioStreams1 = SimplifiedAudioStream.fromFile(file1)
        val audioStreams2 = SimplifiedAudioStream.fromFile(file2)

        val selectedAudioStreams = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        val convertedAudioStreams = selectedAudioStreams.map { (audioFile, audioStream) ->
            val convertedFiles = audioStreamToFlac.convertToFLAC(audioFile)
            val updatedFile = if (convertedFiles.isNotEmpty()) convertedFiles.first() else audioFile
            Pair(updatedFile, audioStream)
        }

        val ffmpegCommand = buildFfmpegCommand(videoFile, convertedAudioStreams)

        val streamTime = setStreams.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(videoFile).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(ffmpegCommand, streamTime)
    }

    private fun buildFfmpegCommand(
        videoFile: File,
        selectedAudioStreams: List<Pair<File, AudioStream>>,
        fileUtilities: FileUtilities = FileUtilitiesDefault(),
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
            command.add("${index + 1}:${stream.index}")
        }

        command.add("-map_metadata")
        command.add("0")

        selectedAudioStreams.forEachIndexed { index, _ ->
            val inputIndex = index + 1
            command.add("-map_metadata")
            command.add("$inputIndex")
        }

        command.add("-c")
        command.add("copy")

        command.add("-strict")
        command.add("-2")

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parent, "${videoFile.nameWithoutExtension} merged.mp4")
        )

        fileUtilities.openOnExit(outputFile)

        command.add(outputFile.absolutePath)

        return command.toTypedArray()
    }
}
