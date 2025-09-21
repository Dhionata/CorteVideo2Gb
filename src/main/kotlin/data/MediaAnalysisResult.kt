package data

import data.streams.audio.AudioStream
import data.streams.file.MediaFile
import data.streams.subtitle.SubtitleStream
import data.streams.video.VideoStream

/**
 * A data class that holds a comprehensive, structured analysis of a media file.
 *
 * This object is intended to be created once per file analysis and then passed
 * throughout the processing pipeline to avoid redundant calls to analysis tools
 * like ffprobe or mediainfo.
 *
 * @property mediaFile Contains general information about the media container itself.
 * @property videoStreams A list of all video streams found in the file.
 * @property audioStreams A list of all audio streams found in the file.
 * @property subtitleStreams A list of all subtitle streams found in the file.
 */
data class MediaAnalysisResult(
    val mediaFile: MediaFile,
    val videoStreams: List<VideoStream>,
    val audioStreams: List<AudioStream>,
    val subtitleStreams: List<SubtitleStream>,
)
