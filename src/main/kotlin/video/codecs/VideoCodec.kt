package video.codecs

import merge.AudioMerger
import merge.FfprobeAudioMerger
import java.io.File

interface VideoCodec {
    fun reencode(videoFile: File, flacFiles: Set<File> = emptySet(), audioMerger: AudioMerger = FfprobeAudioMerger()): File
}
