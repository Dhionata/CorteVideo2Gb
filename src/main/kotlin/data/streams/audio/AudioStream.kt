package data.streams.audio

import java.io.File

/**
 * Defines a contract for representing the properties of a single audio stream
 * within a media file.
 *
 * Implementations of this interface are expected to hold metadata extracted
 * about an audio stream, such as its index, language, codec, etc.
 * These properties are often gathered from external tools (like ffprobe or mediainfo)
 * and implementations like [SimplifiedAudioStream] may consolidate data from
 * multiple sources.
 *
 * All properties are nullable (`var ... : Type?`), reflecting that metadata might be
 * incomplete or unavailable from the source media or extraction tool.
 *
 * @see SimplifiedAudioStream A concrete implementation that merges data from providers.
 */
interface AudioStream {

    /**
     * The unique identifier or index of the stream within the media file.
     * Often represented as a string like "a:0", "a:1", or just "1", "2".
     * Nullable if the index cannot be determined.
     */
    var index: String?

    /**
     * The language code of the audio stream, typically following ISO 639 standards
     * (e.g., "eng" for English, "jpn" for Japanese).
     * Nullable if the language is not specified.
     */
    var language: String?

    /**
     * The name or identifier of the audio codec used for this stream
     * (e.g., "aac", "flac", "ac3", "opus").
     * Nullable if the codec cannot be identified.
     */
    var codec: String?

    /**
     * The audio sample rate in Hertz (Hz) (e.g., "44100", "48000").
     * Nullable if the sample rate is unknown.
     */
    var sampleRate: String?

    /**
     * The number of audio channels in the stream (e.g., "2" for stereo, "6" for 5.1 surround).
     * Nullable if the channel count is unknown.
     */
    var channels: String?

    /**
     * The bitrate of the audio stream, often expressed in bits per second (bps)
     * (e.g., "192000", "320k"). Implementations might store related info like packet size
     * if bitrate isn't directly available.
     * Nullable if the bitrate is unknown or not applicable.
     */
    var bitrate: String?

    /**
     * An optional title or descriptive label associated with the audio stream
     * (e.g., "Commentary", "Director's Cut Audio").
     * Nullable if no title is provided in the metadata.
     */
    var title: String?

    /**
     * A reference to the original media [File] from which this stream's
     * information was extracted. Useful for context when handling multiple files
     * or streams derived from different sources.
     * Nullable if the source file context is not tracked or relevant.
     */
    var originalSourceFile: File?
}
