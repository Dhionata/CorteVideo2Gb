package video.subtitle

import data.Message
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import java.io.File
import java.text.MessageFormat
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider

class FfmpegVideoSubtitle(
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val streamsImplementations: Set<Streams>,
) : VideoSubtitle {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegVideoSubtitle::class.java)
    }

    override fun hardSubtitles(videoFile: File, subtitleFile: File) {
        val streamsUtil = streamsImplementations.first()

        if (!streamsUtil.isSubtitleExtensionSupportedForHardcoding(subtitleFile)) {
            val message = MessageFormat.format(
                Message().messages.getString("unsupported_subtitle_format"),
                subtitleFile.extension
            )
            userNotifier.showError(message)
            logger.error(message)
            return
        }

        val availableCodecs = codecsProvider.getAvailableCodecs()

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_with_subs.mp4")
        )

        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        if (videoFile.parentFile != subtitleFile.parentFile && !File(videoFile.parentFile, subtitleFile.name).exists()) {
            logger.info("Copying ${subtitleFile.name} to ${videoFile.parentFile}")

            val copy = subtitleFile.copyTo(File(videoFile.parentFile, subtitleFile.name)).also {
                it.deleteOnExit()
                logger.info("${subtitleFile.name} temporarily copied to video folder")
            }

            if (!copy.exists()) {
                userNotifier.showWarning("Failed to copy ${subtitleFile.name} to video folder")
                return
            } else {
                logger.info("${subtitleFile.name} copied successfully")
            }
        }

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-hide_banner")
        command.add("-i")
        command.add(videoFile.path)

        val subtitleFilter = if (subtitleFile.extension == "ass") "ass='${subtitleFile.name}'" else "subtitles='${subtitleFile.name}'"
        command.add("-vf")
        command.add(subtitleFilter)

        command.add("-c:v")
        command.add(selectedCodec)

        command.add("-map")
        command.add("0:s?")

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

        val unsupportedAudioStreams = streamsImplementations.firstNotNullOf { it.getUnsupportedAudioStreams(videoFile) }
        val streamIndexToFlacFileIndex = unsupportedAudioStreams.mapIndexed { index, audioStream ->
            audioStream.index?.toInt() to (index + 1)
        }.toMap()

        val audioStreams = streamsImplementations.firstNotNullOf { it.getAudioStreams(videoFile) }

        command.add("-map")
        command.add("0:v")

        audioStreams.forEach { audioStream ->
            val streamIndex = audioStream.index?.toIntOrNull() ?: error("Audio stream index not found")
            command.add("-map")
            command.add("0:$streamIndex")
        }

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

        command.add("-c:s")
        command.add("mov_text")

        command.add("-map_metadata")
        command.add("0")
        command.add(outputFile.path)

        commandRunner.runCommand(command.toTypedArray(), videoFile.parentFile)
    }
}
