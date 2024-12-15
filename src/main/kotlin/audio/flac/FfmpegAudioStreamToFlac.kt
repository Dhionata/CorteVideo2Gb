package audio.flac

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.Streams
import java.io.File
import java.util.logging.Logger

class FfmpegAudioStreamToFlac(private val fileUtilities: FileUtilities = FileUtilitiesDefault()) : AudioStreamToFlac {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToFLAC(inputFile: File, commandRunner: CommandRunner, streamsImplementations: List<Streams>): List<File> {
        val unsupportedStreams = streamsImplementations.firstNotNullOf { impl -> impl.getUnsupportedAudioStreams(inputFile) }
        val flacFiles = mutableListOf<File>()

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
                "ffmpeg", "-i", inputFile.absolutePath, "-map", "0:$streamIndex", "-c:a", "flac", "-compression_level", "8", flacFile.absolutePath
            )

            val streamTime = streamsImplementations.firstNotNullOf { impl ->
                impl.getVideoDurationInSeconds(inputFile).takeIf { it != 0.0 }
            }

            commandRunner.runCommand(command, streamTime)
        }

        return flacFiles
    }
}
