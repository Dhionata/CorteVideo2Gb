package merge

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.Streams
import data.streams.audio.StreamsSelectorForAudio
import ui.UserNotifier
import java.io.File
import java.util.logging.Logger

class FfprobeAudioMerger : AudioMerger {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner,
        userNotifier: UserNotifier,
        setStreams: Set<Streams>,
        audioStreamToFlac: AudioStreamToFlac,
    ) {
        val videoFile = userNotifier.selectVideoStream(file1, file2)

        val selectedStreamsImpl = StreamsSelectorForAudio(setStreams).whichStreams(listOf(file1, file2))

        logger.info("selectedStreamsImpl: ${selectedStreamsImpl.javaClass.name}")

        val audioStreams1 = selectedStreamsImpl.getAudioStreams(file1)
        val audioStreams2 = selectedStreamsImpl.getAudioStreams(file2)

        val selectedAudioStreams = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        selectedAudioStreams.map { pair ->
            audioStreamToFlac.convertToFLAC(pair.first)
        }

        val ffmpegCommand = buildFfmpegCommand(videoFile, selectedAudioStreams)

        val streamTime = setStreams.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(videoFile).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(ffmpegCommand, streamTime)
    }

    private fun buildFfmpegCommand(
        videoFile: File,
        selectedAudioStreams: List<Pair<File, Map<String, String>>>,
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
            command.add("${index + 1}:${stream["index"] ?: stream["@typeorder"]}")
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
