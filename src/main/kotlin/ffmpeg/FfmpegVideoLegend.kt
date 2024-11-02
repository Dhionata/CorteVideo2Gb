package ffmpeg

import data.CommandRunnerImp
import data.FileUtilities
import ffprobe.FfprobeStreams
import interfaces.Codecs
import interfaces.CommandRunner
import interfaces.Streams
import interfaces.SubtitleCodecs
import interfaces.VideoLegend
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.io.File
import java.util.logging.Logger

class FfmpegVideoLegend(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val streams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilities(),
    private val codecs: Codecs = FfmpegVideoCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val subtitleCodecs: SubtitleCodecs = FfmpegSubtitleCodecs()
) : VideoLegend {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun buildAndRunCommand(videoFile: File, subtitleFile: File) {
        val videoBitrate = streams.getVideoBitrate(videoFile)

        val availableCodecs = codecs.getAvailableCodecs()

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_with_subs.mp4")
        )

        val targetSubtitleFile = File.createTempFile("videosubtitle${(-1000000000000000..9999999999999999).random()}", ".srt").also {
            it.deleteOnExit()
        }

        subtitleFile.copyTo(targetSubtitleFile, true)

        val charset = subtitleCodecs.charset(targetSubtitleFile)
        logger.info(charset.toString())

        val supportedSubtitleCodecs = subtitleCodecs.getSupportedSubtitleCodecs()

        if (charset.toString() !in supportedSubtitleCodecs) {
            subtitleCodecs.convertSubtitleIfNeeded(targetSubtitleFile, "srt", charset.toString())
        }

        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info(selectedCodec)

        val command = arrayOf(
            "ffmpeg",
            "-i",
            videoFile.absolutePath,
            "-vf",
            "${targetSubtitleFile.name}",
            "-c:v",
            selectedCodec,
            "-b:v",
            "$videoBitrate",
            "-preset",
            "slow",
            "-c:a",
            "copy",
            outputFile.absolutePath
        )

        commandRunner.runCommand(command, streams.getDuration(videoFile))
    }
}
