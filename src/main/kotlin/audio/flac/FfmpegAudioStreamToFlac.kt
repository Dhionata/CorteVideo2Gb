package audio.flac

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.streams.audio.AudioStream
import java.io.File
import org.slf4j.LoggerFactory

class FfmpegAudioStreamToFlac(
    private val fileUtilities: FileUtilities,
    private val commandRunner: CommandRunner,
    private val streamsImplementations: Set<Streams>,
) : AudioStreamToFlac {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegAudioStreamToFlac::class.java)
    }

    override fun convertToFlacAllUnsupported(inputFile: File): Set<File> {
        val unsupportedStreams = streamsImplementations.firstNotNullOf { impl -> impl.getUnsupportedAudioStreams(inputFile) }
        val flacFiles = mutableSetOf<File>()

        unsupportedStreams.forEachIndexed { index, audioStream ->
            logger.info("Audio stream not supported!\nStreamMap:\n{}", audioStream)

            val flacFile = fileUtilities.generateUniqueFileName(
                File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_${index}.flac")
            ).also {
                logger.info("$it will be deleted on exit!")
                it.deleteOnExit()
            }

            flacFiles.add(flacFile)

            val command = arrayOf(
                "ffmpeg", "-hide_banner", "-i", inputFile.path, "-map", "0:${audioStream.index}", "-map_metadata", "0", "-c:a", "flac", "-compression_level", "8", flacFile.path
            )

            commandRunner.runCommand(command)
        }

        return flacFiles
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

    override fun mapToAudioStream(
        inputFile: File,
        commandList: MutableList<String>,
    ): List<AudioStream> {
        val audioStreams = streamsImplementations.firstNotNullOf { it.getAudioStreams(inputFile) }
        val unsupportedAudioStreams = streamsImplementations.firstNotNullOf { it.getUnsupportedAudioStreams(inputFile) }

        val streamIndexToFileIndex = unsupportedAudioStreams.mapIndexed { index, audioStream ->
            val streamIndex = audioStream.index ?: error("Audio stream index not found")
            streamIndex to (index + 1)
        }.toMap()

        audioStreams.forEach { audioStream ->
            val streamIndex = audioStream.index ?: error("Audio stream index not found")

            val inputSpecifier = if (streamIndexToFileIndex.containsKey(streamIndex)) {
                val inputIndex = streamIndexToFileIndex[streamIndex]!!
                "$inputIndex:a:0"
            } else {
                "0:$streamIndex"
            }
            commandList.add("-map")
            commandList.add(inputSpecifier)
        }
        return audioStreams
    }
}
