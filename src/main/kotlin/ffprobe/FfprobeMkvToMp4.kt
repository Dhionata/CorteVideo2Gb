package ffprobe

import data.FileUtilities
import interfaces.CommandRunner
import interfaces.MkvToMp4
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfprobeMkvToMp4() : MkvToMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToMp4(
        inputFile: File,
        parentDir: File,
        commandRunner: CommandRunner,
        streams: Streams
    ): String {
        return if (!inputFile.extension.equals("mp4", true)) {
            logger.info("${inputFile.extension.lowercase()} file detected, converting to MP4…")

            val mp4File = File(parentDir, "${inputFile.nameWithoutExtension}.mp4")
            logger.info("$mp4File")

            val finalOutputFile = FileUtilities().generateUniqueFileName(mp4File)
            logger.info("$finalOutputFile")

            val ffmpegCommand = arrayOf(
                "ffmpeg", "-i", inputFile.absolutePath, "-c", "copy", "-sn", "-map", "0", finalOutputFile.absolutePath
            )
            logger.info("ffmpeg command:\n${ffmpegCommand.joinToString(" ")}")

            commandRunner.runCommand(ffmpegCommand, streams.getDuration(inputFile))

            finalOutputFile.absolutePath
        } else {
            inputFile.absolutePath
        }
    }
}
