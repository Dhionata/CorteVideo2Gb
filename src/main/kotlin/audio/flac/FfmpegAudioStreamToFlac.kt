package audio.flac

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.Streams
import java.io.File
import java.util.logging.Logger

class FfmpegAudioStreamToFlac(private val fileUtilities: FileUtilities = FileUtilitiesDefault()) : AudioStreamToFlac {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToFlacAllUnsupported(inputFile: File, commandRunner: CommandRunner, streamsImplementations: Set<Streams>): Set<File> {
        val unsupportedStreams = streamsImplementations.firstNotNullOf { impl -> impl.getUnsupportedAudioStreams(inputFile) }
        val flacFiles = mutableSetOf<File>()

        unsupportedStreams.forEachIndexed { index, (streamIndex, streamMap) ->
            logger.info("Audio stream don't supported!\nStreamMap:\n$streamMap")

            val flacFile = fileUtilities.generateUniqueFileName(
                File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_${index}.flac")
            ).also {
                logger.info("$it will be deleted on exit!")
                it.deleteOnExit()
            }

            flacFiles.add(flacFile)

            val command = arrayOf(
                "ffmpeg", "-i", inputFile.path, "-map", "0:$streamIndex", "-c:a", "flac", "-compression_level", "8", flacFile.path
            )

            val streamTime = streamsImplementations.firstNotNullOf { impl ->
                impl.getVideoDurationInSeconds(inputFile).takeIf { it != 0.0 }
            }

            commandRunner.runCommand(command, streamTime)
        }

        return flacFiles
    }

    override fun convertSpecificStreamToFLAC(
        inputFile: File,
        streamIndexToConvert: String,
        commandRunner: CommandRunner,
        streamsImplementations: Set<Streams>,
    ): File? {
        logger.info("Attempting specific conversion: stream index $streamIndexToConvert from ${inputFile.name}")

        val flacFile = fileUtilities.generateUniqueFileName(
            File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_stream_${streamIndexToConvert}.flac")
        ).also {
            logger.info("Temporary FLAC file: ${it.path} - will be deleted on exit!")
            it.deleteOnExit()
        }

        val command = arrayOf(
            "ffmpeg", "-i", inputFile.path, "-map", "0:$streamIndexToConvert", "-c:a", "flac", "-compression_level", "8", flacFile.path
        )

        val streamTime = streamsImplementations.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(inputFile).takeIf { it != 0.0 }
        }

        return try {
            commandRunner.runCommand(command, streamTime)
            if (flacFile.exists() && flacFile.length() > 0) {
                logger.info("Successfully converted stream $streamIndexToConvert to ${flacFile.name}")
                flacFile
            } else {
                logger.warning("Conversion command finished, but output file ${flacFile.name} is missing or empty.")
                null
            }
        } catch (e: Exception) {
            logger.severe("Error during FLAC conversion for stream $streamIndexToConvert from ${inputFile.name}: ${e.message}")
            null
        }
    }
}
