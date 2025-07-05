package video.reencode

import data.bitrate.BitRateCalculator
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.streams.audio.AudioStream
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider
import java.io.File
import kotlin.math.pow

class FfmpegFileRecoder(
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val streamsImplementations: Set<Streams>,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val bitRateCalculator: BitRateCalculator,
) : FileRecoder {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegFileRecoder::class.java)
    }

    override fun recodeFile(inputFile: File, desiredSizeInGB: Double?): File {
        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("Selected codec: $selectedCodec")

        val audioStreams = streamsImplementations.firstNotNullOf { it.getAudioStreams(inputFile) }
        val durationInSeconds = streamsImplementations.firstNotNullOf { it.getVideoStreamDurationInSeconds(inputFile) }
        logger.info("Video duration: $durationInSeconds seconds")
        logger.info("Found ${audioStreams.size} audio streams.")

        val videoBitrate = if (desiredSizeInGB == null) {
            bitRateCalculator.calculateBitRate(inputFile)
        } else {
            desiredSizeInGB * 8 * 1024.0.pow(3) / durationInSeconds
        }

        if (videoBitrate <= 0.0) {
            logger.warn("Desired size not specified or invalid. Using Constant Quality mode.")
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
        videoBitrate: Double,
    ): List<String> {
        val ffmpegCommand = mutableListOf<String>()
        ffmpegCommand.add("ffmpeg")
        ffmpegCommand.add("-hide_banner")
        ffmpegCommand.add("-y")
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

        ffmpegCommand.add("-b:v")
        ffmpegCommand.add(videoBitrate.toString())

        ffmpegCommand.add("-c:s")

        if (outputFile.extension == "mp4") {
            ffmpegCommand.add("mov_text")
        } else {
            ffmpegCommand.add("copy")
        }

        val codecPresetMap = mapOf(
            "libsvtav1" to "0",
            "av1_nvenc" to "p7",
            "hevc_nvenc" to "p7",
        )

        ffmpegCommand.add("-preset")

        val preset = codecPresetMap[selectedCodec] ?: "slower"
        ffmpegCommand.add(preset)

        audioStreams.forEachIndexed { i, audioStream ->
            val outputContainerExtension = outputFile.extension.lowercase()
            val audioCodec = if (audioStream.codec?.contains("pcm", true) == true && outputContainerExtension == "mp4") {
                logger.info("Audio stream ${audioStream.index} is PCM and output is MP4. Converting to FLAC.")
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
        ffmpegCommand.add("-map_chapters")
        ffmpegCommand.add("0")

        ffmpegCommand.add(outputFile.path)
        return ffmpegCommand
    }
}
