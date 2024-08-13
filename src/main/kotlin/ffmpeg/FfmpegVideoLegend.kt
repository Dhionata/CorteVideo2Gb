package ffmpeg

import data.CommandRunnerImp
import data.FileUtilities
import ffprobe.FfprobeStreams
import interfaces.CommandRunner
import interfaces.Streams
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import javax.swing.JOptionPane

class FfmpegVideoLegend(
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val ffprobeStreams: Streams = FfprobeStreams(),
    private val fileUtilities: FileUtilities = FileUtilities()
) {
    fun buildAndRunCommand(videoFile: File, subtitleFile: File) {
        val streams = ffprobeStreams.getStreamsInfo(videoFile)
        val videoStream = streams.firstOrNull { it["codec_type"] == "video" }

        if (videoStream == null) {
            throw RuntimeException("No video stream found in the file.")
        }

        val videoBitrate = videoStream["bit_rate"]?.toIntOrNull() ?: 1000_000 // default 1000 kbps
        val availableCodecs = getAvailableCodecs()

        val selectedCodec = JOptionPane.showInputDialog(
            null,
            "Select a codec to use:",
            "Codec Selection",
            JOptionPane.QUESTION_MESSAGE,
            null,
            availableCodecs,
            availableCodecs[0]
        ) as? String ?: "libx265"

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

        commandRunner.runCommand(command, ffprobeStreams.getDuration(videoFile))
    }

    private fun getAvailableCodecs(): Array<String> {
        val availableEncoders = mutableListOf<String>()
        try {
            val process = ProcessBuilder("ffmpeg", "-encoders")
                .redirectErrorStream(true)
                .start()

            BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                var line: String?
                var inListSection = false
                while (reader.readLine().also { line = it } != null) {
                    line = line?.trim() ?: continue

                    if (line.startsWith("------")) {
                        inListSection = true
                        continue
                    }

                    if (inListSection && line.isNotBlank()) {
                        val matchResult = Regex("""^[VASFSXBD\.]{6}\s+(\S+)""").find(line)
                        if (matchResult != null) {
                            val encoderName = matchResult.groupValues[1]
                            availableEncoders.add(encoderName)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return availableEncoders.toTypedArray()
    }
}
