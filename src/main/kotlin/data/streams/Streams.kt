package data.streams

import data.segment.DefaultTimeCalculator
import data.segment.TimeCalculator
import data.streams.audio.AudioStream
import java.io.File

interface Streams {
    val supportedAudioCodecs: Set<String>
        get() = setOf(
            "aac",        // Advanced Audio Codec
            "mp3",        // MPEG-1 Audio Layer 3
            "ac3",        // Dolby Digital
            "eac3",       // Dolby Digital Plus
            "alac",       // Apple Lossless Audio Codec
            "opus",       // Opus
            "mp2",        // MPEG Layer II Audio
            "pcm_s16le",  // PCM Signed 16-bit Little Endian
            "pcm_s24le",  // PCM Signed 24-bit Little Endian
            "amr_nb",     // Adaptive Multi-Rate Narrow Band
            "amr_wb",     // Adaptive Multi-Rate Wide Band
            "flac",       // Free Lossless Audio Codec
            "dts",        // Digital Theater Systems
        )

    fun getStreamsInfo(file: File): List<Map<String, String>>
    fun getAudioStreams(file: File): List<AudioStream>
    fun getUnsupportedAudioStreams(file: File): List<AudioStream>
    fun getVideoStream(file: File): Map<String, String>
    fun getVideoBitRate(file: File): Int
    fun getVideoDurationInSeconds(file: File, timeCalculator: TimeCalculator = DefaultTimeCalculator()): Double
    fun getTotalVideoDurationFromList(files: List<File>): Double
    fun getVideoFps(file: File): Double
    fun getTotalFrames(file: File): Long
}
