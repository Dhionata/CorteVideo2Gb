package audio.flac

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.SimplifiedAudioStream
import data.streams.Streams
import java.io.File
import java.util.logging.Logger

class FfmpegAudioStreamToFlac(private val fileUtilities: FileUtilities = FileUtilitiesDefault()) : AudioStreamToFlac {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToFLAC(inputFile: File, commandRunner: CommandRunner, streams: Streams): List<File> {
        val unsupportedStreams = streams.getUnsupportedAudioStreams(inputFile)
        val flacFiles = mutableListOf<File>()

        unsupportedStreams.forEachIndexed { index, (streamIndex, streamMap) ->
            logger.info("Audio stream don't supported!\nStreamMap:\n$streamMap")
            val simplifiedAudioStream = SimplifiedAudioStream(streamMap)

            val bitRate = simplifiedAudioStream.bitrate?.toLongOrNull() ?: 0L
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
            )

            commandRunner.runCommand(command, streams.getDuration(inputFile))

            logger.info("Converted FLAC file size: ${flacFile.length()}")
        }

        return flacFiles
    }
}
