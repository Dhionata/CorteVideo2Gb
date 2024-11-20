package mp4

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.command.CommandRunner
import data.command.CommandRunnerImp
import data.streams.FfprobeStreams
import data.streams.Streams
import video.codecs.FfmpegVideoCodec
import video.codecs.VideoCodec
import java.io.File

interface ConverterMp4 {
    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerImp(),
        streams: Streams = FfprobeStreams(),
        trueHDToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
        videoCodec: VideoCodec = FfmpegVideoCodec(),
    ): File
}
