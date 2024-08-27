package interfaces

import data.CommandRunnerImp
import ffmpeg.FfmpegAudioStreamToFlac
import ffmpeg.FfmpegVideoCodec
import ffprobe.FfprobeStreams
import java.io.File

interface MkvToMp4 {
    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerImp(),
        streams: Streams = FfprobeStreams(),
        trueHDToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
        videoCodec: VideoCodec = FfmpegVideoCodec()
    ): File
}
