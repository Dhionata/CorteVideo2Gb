package ffmpeg

import data.CommandRunnerImp
import data.FileUtilitiesDefault
import ffprobe.FfprobeStreams
import interfaces.Codecs
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.Streams
import interfaces.VideoSubtitle
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.io.File
import java.util.logging.Logger

class FfmpegVideoSubtitle(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val streams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
    private val codecs: Codecs = FfmpegVideoCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) : VideoSubtitle {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun buildAndRunCommand(videoFile: File, subtitleFile: File) {
        val videoBitrate = streams.getVideoBitrate(videoFile)

        val availableCodecs = codecs.getAvailableCodecs()

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_with_subs.mp4")
        )

        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info(selectedCodec)

        val command = arrayOf(
            "ffmpeg",
            "-i",
            videoFile.absolutePath,
            "-vf",
            "subtitles=${subtitleFile.name}",
            "-c:v",
            selectedCodec,
            "-b:v",
            "$videoBitrate",
            "-preset",
            "slow",
            "-c:a",
            "copy",
            outputFile.absolutePath
        ).also {
            logger.info(it.toString())
        }

        commandRunner.runCommand(command, streams.getDuration(videoFile))
    }
}
