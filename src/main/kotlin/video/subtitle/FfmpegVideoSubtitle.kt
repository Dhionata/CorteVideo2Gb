package video.subtitle

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.Streams
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import video.codecs.Codecs
import video.codecs.FfmpegCodecs
import java.io.File
import java.util.logging.Logger

class FfmpegVideoSubtitle(
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val streams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
) : VideoSubtitle {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun hardSubtitles(videoFile: File, subtitleFile: File) {
        val videoBitrate = streams.getVideoBitRate(videoFile)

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
            "-c:permissions",
            "copy",
            outputFile.absolutePath
        )

        commandRunner.runCommand(command, streams.getVideoDurationInSeconds(videoFile))
    }
}
