package ffmpeg

import data.FileUtilities
import interfaces.CommandRunner
import interfaces.Streams
import interfaces.TrueHDToFlac
import java.io.File
import java.util.logging.Logger

class FfmpegTrueHDToFlac : TrueHDToFlac {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertTrueHDToFLAC(inputFile: File, commandRunner: CommandRunner, streams: Streams): List<File> {
        val trueHDStreams = streams.getTrueHDStreams(inputFile)
        val flacFiles = mutableListOf<File>()

        trueHDStreams.forEachIndexed { index, (streamIndex, _) ->
            val flacFile = FileUtilities().generateUniqueFileName(
                File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_${index}.flac")
            )
            flacFiles.add(flacFile)
            commandRunner.runCommand(buildFlacCommand(inputFile, streamIndex, flacFile), streams.getDuration(inputFile))
        }

        return flacFiles
    }

    private fun buildFlacCommand(inputFile: File, streamIndex: Int, flacFile: File): Array<String> {
        return arrayOf(
            "ffmpeg", "-i", inputFile.absolutePath, "-map", "0:$streamIndex", "-c:a", "flac", flacFile.absolutePath
        ).also {
            logger.info("FFmpeg FLAC command: ${it.joinToString(" ")}")
        }
    }
}
