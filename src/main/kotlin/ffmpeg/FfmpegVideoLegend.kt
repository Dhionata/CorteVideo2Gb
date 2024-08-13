package ffmpeg

import data.CommandRunnerImp
import data.FileUtilities
import ffprobe.FfprobeStreams
import interfaces.Codecs
import interfaces.CommandRunner
import interfaces.Streams
import interfaces.VideoLegend
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.io.File

class FfmpegVideoLegend(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val streams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilities(),
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier()
) : VideoLegend {
    override fun buildAndRunCommand(videoFile: File, subtitleFile: File) {
        val videoBitrate = streams.getVideoBitrate(videoFile)
        val availableCodecs = codecs.getAvailableCodecs()

        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_with_subs.mp4")
        )

        val targetSubtitleFile = File(outputFile.parentFile, "videosubtitlevf.srt").also {
            it.deleteOnExit()
        }

        subtitleFile.copyTo(targetSubtitleFile, overwrite = true)

        val command = arrayOf(
            "ffmpeg",
            "-i", videoFile.absolutePath,
            "-vf", "subtitles=videosubtitlevf.srt",
            "-c:v", selectedCodec,
            "-b:v", "$videoBitrate",
            "-preset", "slow",
            "-c:a", "copy",
            outputFile.absolutePath
        )

        commandRunner.runCommand(command, streams.getDuration(videoFile))
    }
}
