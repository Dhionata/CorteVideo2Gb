package ffprobe

import FileUtilities
import ffmpeg.FfmpegCommandRunnerImp
import interfaces.FfmpegCommandRunner
import java.io.File
import java.io.IOException
import java.util.logging.Logger

class FfprobeMkvToMp4(private val commandRunner: FfmpegCommandRunner = FfmpegCommandRunnerImp()) {
    private val logger = Logger.getLogger(this::class.java.name)

    @Throws(IOException::class, InterruptedException::class)
    fun convertToMp4(inputFile: File, parentDir: File, fileName: String): String {
        return if (inputFile.extension.equals("mkv", ignoreCase = true)) {
            logger.info("MKV file detected, converting to MP4…")
            val mp4File = File(parentDir, "$fileName.mp4")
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
