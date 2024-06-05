package interfaces

import ffmpeg.FfmpegCommandRunnerImp
import java.io.File

interface MkvToMp4 {
    fun convertToMp4(
        inputFile: File, parentDir: File,
        commandRunner: FfmpegCommandRunner = FfmpegCommandRunnerImp(),
    ): String
}
