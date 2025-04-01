package video.subtitle

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import video.codecs.Codecs
import video.codecs.FfmpegCodecs
import java.io.File
import java.util.logging.Logger

class FfmpegVideoSubtitle(
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val streamsList: List<Streams> = listOf(FfprobeStreams(), MediainfoStreams()),
) : VideoSubtitle {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun hardSubtitles(videoFile: File, subtitleFile: File) {
        val availableCodecs = codecs.getAvailableCodecs()

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_with_subs.mp4")
        )

        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        if (videoFile.parentFile != subtitleFile.parentFile && !File(videoFile.parentFile, subtitleFile.name).exists()) {
            subtitleFile.copyTo(File(videoFile.parentFile, subtitleFile.name)).also {
                it.deleteOnExit()
                logger.info("${subtitleFile.name} temporarily copied to video folder")
            }
        }

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-i")
        command.add(videoFile.path)

        val subtitleFilter = if (subtitleFile.extension == "ass") "ass=${subtitleFile.name}" else "subtitles=${subtitleFile.name}"
        command.add("-vf")
        command.add(subtitleFilter)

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

        val unsupportedAudioStreams = streamsList.firstNotNullOf { it.getUnsupportedAudioStreams(videoFile) }
        val streamIndexToFlacFileIndex = unsupportedAudioStreams.mapIndexed { index, audioStream ->
            audioStream.index?.toInt() to (index + 1)
        }.toMap()

        val audioStreams = streamsList.firstNotNullOf { it.getAudioStreams(videoFile) }

        // Mapeia o fluxo de vídeo
        command.add("-map")
        command.add("0:v")

        // Mapeia cada fluxo de áudio
        audioStreams.forEach { audioStream ->
            val streamIndex = audioStream.index?.toIntOrNull() ?: error("Audio stream index not found")
            command.add("-map")
            command.add("0:$streamIndex")
        }

        // Configura os parâmetros de re-encode/cópia para cada fluxo de áudio
        audioStreams.forEachIndexed { i, audioStream ->
            val streamIndex = audioStream.index?.toIntOrNull() ?: error("Audio stream index not found")
            val audioCodec = if (streamIndexToFlacFileIndex.containsKey(streamIndex)) "flac" else "copy"
            command.add("-c:a:$i")
            command.add(audioCodec)
            if (audioCodec == "flac") {
                command.add("-compression_level")
                command.add("8")
            }
        }

        command.add("-map_metadata")
        command.add("0")
        command.add("-sn")
        command.add(outputFile.path)

        val streamTime = streamsList.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(videoFile).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(command.toTypedArray(), streamTime)
    }
}
