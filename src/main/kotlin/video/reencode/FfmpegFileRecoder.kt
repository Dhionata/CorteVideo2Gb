package video.reencode

import data.bitrate.BitRateCalculator
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.streams.audio.AudioStream
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import java.io.File
import java.util.logging.Logger

class FfmpegFileRecoder(
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val streamsImplementations: Set<Streams>,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val bitrateCalculator: BitRateCalculator,
) : FileRecoder {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun recodeFile(inputFile: File, desiredSizeInGB: Double?): File {
        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("Selected codec: $selectedCodec")

        val audioStreams = streamsImplementations.firstNotNullOf { it.getAudioStreams(inputFile) }
        val durationInSeconds = streamsImplementations.firstNotNullOf { it.getVideoStreamDurationInSeconds(inputFile) }
        logger.info("Video duration: $durationInSeconds seconds")
        logger.info("Found ${audioStreams.size} audio streams.")

        val useBitrateCalculation = desiredSizeInGB != null && desiredSizeInGB > 0.0
        var videoBitrate = 0.0

        if (useBitrateCalculation) {
            videoBitrate = bitrateCalculator.calculateBitRate(inputFile)
        }

        if (videoBitrate <= 0.0) {
            logger.warning("Desired size not specified or invalid. Using Constant Quality mode.")
        }

        val requestedExtension = userNotifier.whichExtension(inputFile.extension)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_recoded.${requestedExtension.ifBlank { inputFile.extension }}"),
        )

        val ffmpegCommand = buildFfmpegCommand(
            inputFile, outputFile, selectedCodec, audioStreams, videoBitrate
        )

        commandRunner.runCommand(ffmpegCommand.toTypedArray())
        return outputFile
    }

    private fun buildFfmpegCommand(
        inputFile: File,
        outputFile: File,
        selectedCodec: String,
        audioStreams: List<AudioStream>,
        videoBitrate: Double?,
    ): List<String> {

        val ffmpegCommand = mutableListOf<String>()
        ffmpegCommand.add("ffmpeg")
        ffmpegCommand.add("-hide_banner")
        ffmpegCommand.add("-i")
        ffmpegCommand.add(inputFile.path)

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v:0")

        audioStreams.forEach { audioStream ->
            val index = audioStream.index ?: throw IllegalStateException("Audio stream index is missing for stream with title: ${audioStream.title}")
            ffmpegCommand.add("-map")
            ffmpegCommand.add("0:$index")
        }

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:s?")

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add(selectedCodec)

        if (videoBitrate != null && videoBitrate > 0) {
            logger.info { "Using Bitrate mode: $videoBitrate bps" }
            ffmpegCommand.add("-b:v")
            ffmpegCommand.add(videoBitrate.toString())
        } else {
            ffmpegCommand.add("-cq:v")
            ffmpegCommand.add("0")
        }

        ffmpegCommand.add("-c:s")
        ffmpegCommand.add("mov_text")

        val codecPresetMap = mapOf(
            "libsvtav1" to "0",
            "av1_nvenc" to "p7",
            "hevc_nvenc" to "p7",
        )

        val preset = codecPresetMap[selectedCodec] ?: "slower"

        ffmpegCommand.add("-preset")
        ffmpegCommand.add(preset)

        audioStreams.forEachIndexed { i, audioStream ->
            val audioCodec = if (audioStream.codec?.contains("pcm", true) == true && (outputFile.extension != inputFile.extension)) {
                logger.info { "Converting PCM audio stream ${audioStream.index} to FLAC for MP4 container compatibility." }
                "flac"
            } else {
                "copy"
            }
            ffmpegCommand.add("-c:a:$i")
            ffmpegCommand.add(audioCodec)

            if (audioCodec == "flac") {
                ffmpegCommand.add("-compression_level")
                ffmpegCommand.add("8")
            }
        }

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        ffmpegCommand.add(outputFile.path)

        return ffmpegCommand
    }
}
