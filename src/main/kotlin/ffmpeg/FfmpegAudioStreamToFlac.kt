package ffmpeg

import data.FileUtilitiesDefault
import interfaces.AudioStreamToFlac
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfmpegAudioStreamToFlac(private val fileUtilities: FileUtilities = FileUtilitiesDefault()) : AudioStreamToFlac {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToFLAC(inputFile: File, commandRunner: CommandRunner, streams: Streams): List<File> {
        val unsupportedStreams = streams.getUnsupportedAudioStreams(inputFile)
        val flacFiles = mutableListOf<File>()

        unsupportedStreams.forEachIndexed { index, (streamIndex, streamMap) ->
            logger.info("Audio stream don't supported!\nStreamMap:\n$streamMap")

            val bitRate = streamMap["bit_rate"]?.toString()?.toLongOrNull() ?: 0L
            val originalSize = bitRate * streams.getDuration(inputFile)

            logger.info("Original stream size: $originalSize")

            val flacFile = fileUtilities.generateUniqueFileName(
                File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_${index}.flac")
            ).also { it.deleteOnExit() }

            flacFiles.add(flacFile)

            val command = arrayOf(
                "ffmpeg",
                "-i",
                inputFile.absolutePath,
                "-map",
                "0:$streamIndex",
                "-c:a",
                "flac",
                "-compression_level",
                "12",
                flacFile.absolutePath
            ).also {
                logger.info("FFmpeg FLAC command: ${it.joinToString(" ")}")
            }

            commandRunner.runCommand(command, streams.getDuration(inputFile))

            logger.info("Converted FLAC file size: ${flacFile.length()}")
        }

        return flacFiles
    }
}
