package mp4.converter

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.streams.FfprobeStreams
import data.streams.Streams
import merge.AudioMerger
import merge.FfprobeAudioMerger
import video.codecs.FfmpegVideoCodec
import video.codecs.VideoCodec
import java.io.File

interface ConverterMp4 {
    fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner = CommandRunnerDefault(),
        streams: Streams = FfprobeStreams(),
        audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac(),
        videoCodec: VideoCodec = FfmpegVideoCodec(),
        audioMerger: AudioMerger = FfprobeAudioMerger(),
    ): File
}
