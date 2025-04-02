package video.codecs

import audio.flac.AudioStreamToFlac
import audio.flac.FfmpegAudioStreamToFlac
import java.io.File

interface VideoCodec {
    fun reencode(videoFile: File, flacFiles: Set<File> = emptySet(), audioStreamToFlac: AudioStreamToFlac = FfmpegAudioStreamToFlac()): File
}
