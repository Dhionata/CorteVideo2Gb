package audio.flac

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.audio.AudioStream
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

/**
 * FFmpeg-based implementation of the [AudioStreamToFlac] interface.
 *
 * This class handles the extraction and conversion of specific audio streams into the FLAC format
 * using the FFmpeg command-line tool. It supports parallel conversion of multiple streams using coroutines.
 *
 * @property fileUtilities Service used to generate temporary file names and paths.
 * @property commandRunner Service responsible for executing the FFmpeg commands.
 */
class FfmpegAudioStreamToFlac(
    private val fileUtilities: FileUtilities,
    private val commandRunner: CommandRunner,
) : AudioStreamToFlac {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegAudioStreamToFlac::class.java)
    }

    /**
     * Asynchronously converts multiple audio streams to FLAC format in parallel.
     *
     * This method utilizes Kotlin coroutines to spawn parallel tasks for each stream conversion,
     * significantly speeding up the process when dealing with multiple unsupported audio tracks.
     *
     * @param streamsToConvert The list of audio streams that require conversion.
     * @param originalFile The source media file containing the streams.
     * @return A map linking the original stream index (as a string) to the generated temporary FLAC [File].
     */
    override fun convertToFlac(
        streamsToConvert: List<AudioStream>,
        originalFile: File,
    ): Map<String, File> = runBlocking {
        val deferredConversions = streamsToConvert.map { audioStream ->
            async(Dispatchers.IO) {
                logger.info("Unsupported audio stream found: {codec: ${audioStream.codec}, index: ${audioStream.index}}")
                val streamIndex = audioStream.index ?: run {
                    logger.error("Cannot convert audio stream as it has no index. Stream details: $audioStream")
                    return@async null
                }

                val flacFile = fileUtilities.generateUniqueFileName(
                    File(originalFile.parentFile, "${originalFile.nameWithoutExtension}_${streamIndex}.flac")
                ).also {
                    logger.info("Temporary file $it will be deleted on exit!")
                    it.deleteOnExit()
                }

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
                    "5",
                    flacFile.path
                )

                commandRunner.runCommand(command)
                streamIndex to flacFile
            }
        }

        deferredConversions.awaitAll().filterNotNull().toMap()
    }

    /**
     * Synchronously converts a specific audio stream to a temporary FLAC file.
     *
     * @param inputFile The source media file containing the stream.
     * @param streamIndexToConvert The specific FFmpeg stream index (e.g., "0", "1") to convert.
     * @return The resulting temporary FLAC [File], or `null` if the conversion fails or the output is empty.
     */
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
            "ffmpeg",
            "-hide_banner",
            "-i",
            inputFile.path,
            "-map",
            "0:$streamIndexToConvert",
            "-map_metadata",
            "0",
            "-c:a",
            "flac",
            "-compression_level",
            "5",
            flacFile.path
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

    /**
     * Generates FFmpeg mapping arguments to correctly reference original and converted audio streams.
     *
     * Streams that have been converted to FLAC will be mapped from their respective temporary files,
     * while compatible streams will be mapped directly from the original source file.
     *
     * @param allAudioStreams The list of all audio streams from the original file.
     * @param flacFiles A map associating stream indices to their converted FLAC files.
     * @param commandList The mutable list of FFmpeg arguments being built.
     */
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
