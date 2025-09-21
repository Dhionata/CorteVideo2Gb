package audio.flac

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.audio.AudioStream
import java.io.File
import org.slf4j.LoggerFactory

class FfmpegAudioStreamToFlac(
    private val fileUtilities: FileUtilities,
    private val commandRunner: CommandRunner,
) : AudioStreamToFlac {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegAudioStreamToFlac::class.java)
    }

    override fun convertToFlac(
        streamsToConvert: List<AudioStream>,
        originalFile: File,
    ): Map<String, File> {
        val flacFileMap = mutableMapOf<String, File>()

        streamsToConvert.forEach { audioStream ->
            logger.info("Unsupported audio stream found: {codec: ${audioStream.codec}, index: ${audioStream.index}}")
            val streamIndex = audioStream.index ?: run {
                logger.error("Cannot convert audio stream as it has no index. Stream details: $audioStream")
                return@forEach
            }

            val flacFile = fileUtilities.generateUniqueFileName(
                File(originalFile.parentFile, "${originalFile.nameWithoutExtension}_${streamIndex}.flac")
            ).also {
                logger.info("Temporary file $it will be deleted on exit!")
                it.deleteOnExit()
            }

            flacFileMap[streamIndex] = flacFile

            val command = arrayOf(
                "ffmpeg",
                "-hide_banner",
                "-i",
                originalFile.path,
                "-map",
                "0:$streamIndex",
                "-map_metadata",
                "0",
                "-c:a",
                "flac",
                "-compression_level",
                "8",
                flacFile.path
            )

            commandRunner.runCommand(command)
        }

        return flacFileMap
    }

    override fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
    ): File? {
        logger.info("Attempting specific conversion: stream index $streamIndexToConvert from ${inputFile.name}")

        val flacFile = fileUtilities.generateUniqueFileName(
            File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_stream_${streamIndexToConvert}.flac")
        ).also {
            logger.info("Temporary FLAC file: ${it.path} - will be deleted on exit!")
            it.deleteOnExit()
        }

        val command = arrayOf(
            "ffmpeg", "-hide_banner", "-i", inputFile.path, "-map", "0:$streamIndexToConvert", "-map_metadata", "0", "-c:a", "flac", "-compression_level", "8", flacFile.path
        )

        return try {
            commandRunner.runCommand(command)
            if (flacFile.exists() && flacFile.length() > 0) {
                logger.info("Successfully converted stream $streamIndexToConvert to ${flacFile.name}")
                flacFile
            } else {
                logger.warn("Conversion command finished, but output file ${flacFile.name} is missing or empty.")
                null
            }
        } catch (e: Exception) {
            logger.error("Error during FLAC conversion for stream $streamIndexToConvert from ${inputFile.name}: ${e.message}", e)
            null
        }
    }

    override fun mapAudioStreams(
        allAudioStreams: List<AudioStream>,
        flacFiles: Map<String, File>,
        commandList: MutableList<String>,
    ) {
        // Create a map of FLAC file paths to their future input index in the FFmpeg command.
        // The original file is input 0, so FLAC files start from 1.
        val flacPathToInputIndex = flacFiles.values.map { it.path }.distinct().mapIndexed { i, path -> path to (i + 1) }.toMap()

        allAudioStreams.forEach { audioStream ->
            val streamIndex = audioStream.index ?: run {
                logger.warn("Skipping audio stream in mapping because it has no index: $audioStream")
                return@forEach
            }

            val flacFile = flacFiles[streamIndex]
            val inputSpecifier = if (flacFile != null) {
                // This stream was converted to FLAC. Map from the corresponding FLAC input.
                val inputIndex = flacPathToInputIndex[flacFile.path]
                "$inputIndex:a:0" // Assumes one audio stream per FLAC file
            } else {
                // This stream is compatible. Map from the original file (input 0).
                "0:$streamIndex"
            }
            commandList.add("-map")
            commandList.add(inputSpecifier)
        }
    }
}
