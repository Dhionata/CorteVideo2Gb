package ffprobe

import FileUtilities
import ffmpeg.FfmpegCommandRunnerImp
import interfaces.FfmpegCommandRunner
import interfaces.MkvToMp4
import java.io.File
import java.util.logging.Logger

class FfprobeMkvToMp4(private val commandRunner: FfmpegCommandRunner = FfmpegCommandRunnerImp()) : MkvToMp4 {
    private val logger = Logger.getLogger(this::class.java.name)

    override fun convertToMp4(inputFile: File, parentDir: File): String {
        return if (inputFile.extension.equals("mkv", ignoreCase = true)) {
            logger.info("MKV file detected, converting to MP4…")
            val mp4File = File(parentDir, "${inputFile.nameWithoutExtension}.mp4")
            val finalOutputFile = FileUtilities().generateUniqueFileName(mp4File)
            val ffmpegCommand = arrayOf(
                "ffmpeg", "-i", inputFile.absolutePath, "-c", "copy", "-sn", "-map", "0", finalOutputFile.absolutePath
            )
            commandRunner.runCommand(ffmpegCommand)
            finalOutputFile.absolutePath
        } else {
            inputFile.absolutePath
        }
    }
}
