package mp4.converter

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import video.codecs.FfmpegVideoCodec
import video.codecs.VideoCodec
import java.io.File

interface ConverterMp4 {
    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerDefault(),
        streams: Set<Streams> = setOf(FfprobeStreams(), MediainfoStreams()),
        audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
        videoCodec: VideoCodec = FfmpegVideoCodec(),
    ): File
}
