package interfaces

import data.CommandRunnerImp
import ffmpeg.FfmpegTrueHDToFlac
import ffprobe.FfprobeStreams
import java.io.File

interface MkvToMp4 {
    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerImp(),
        streams: Streams = FfprobeStreams(),
        trueHDToFlac: TrueHDToFlac = FfmpegTrueHDToFlac()
    ): File
}
