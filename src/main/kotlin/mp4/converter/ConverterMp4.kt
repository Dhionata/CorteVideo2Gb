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
    val streams: Set<Streams>
        get() = setOf(FfprobeStreams(), MediainfoStreams())

    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerDefault(),
        audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
        videoCodec: VideoCodec = FfmpegVideoCodec(),
    ): File
}
