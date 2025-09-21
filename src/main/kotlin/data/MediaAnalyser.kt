package data

import data.streams.Streams
import data.streams.audio.SimplifiedAudioStream
import data.streams.file.SimplifiedMediaFile
import data.streams.subtitle.SimplifiedSubtitleStream
import data.streams.video.SimplifiedVideoStream
import java.io.File

/**
 * A service class responsible for performing a comprehensive analysis of a media file.
 *
 * It uses a set of [Streams] implementations (like Ffprobe and Mediainfo) to gather
 * raw stream data, then consolidates this data into a single, structured [MediaAnalysisResult] object.
 * The primary goal is to call the underlying analysis tools only once per file.
 */
class MediaAnalyser(
    private val streamsImplementations: Set<Streams>,
) {
    /**
     * Analyzes the given media file and returns a comprehensive result.
     *
     * @param file The media file to analyze.
     * @return A [MediaAnalysisResult] containing the structured information about the file and its streams.
     */
    fun analyse(file: File): MediaAnalysisResult {
        val allRawStreams = streamsImplementations.flatMap { it.getStreamsInfo(file) }

        val generalInfoMaps = allRawStreams.filter { it.containsKey("format_name") || it["@type"] == "General" }
        val videoStreamMaps = allRawStreams.filter { it["codec_type"] == "video" || it["@type"] == "Video" }
        val audioStreamMaps = allRawStreams.filter { it["codec_type"] == "audio" || it["@type"] == "Audio" }
        val subtitleStreamMaps = allRawStreams.filter { it["codec_type"] == "subtitle" || it["@type"] == "Text" }

        val mediaFile = SimplifiedMediaFile.createFromProviders(generalInfoMaps.map { SimplifiedMediaFile(it, file) }, file)

        val videoStreams = videoStreamMaps.groupBy { it["index"] ?: it["StreamOrder"] ?: "unknown" }.values.map { providerMaps ->
            SimplifiedVideoStream.createFromProviders(providerMaps.map { SimplifiedVideoStream(it, file) }, file)
        }

        val audioStreams = audioStreamMaps.groupBy { it["index"] ?: it["StreamOrder"] ?: "unknown" }.values.map { providerMaps ->
            SimplifiedAudioStream.createFromProviders(providerMaps.map { SimplifiedAudioStream(it, file) }, file)
        }

        val subtitleStreams = subtitleStreamMaps.groupBy { it["index"] ?: it["StreamOrder"] ?: "unknown" }.values.map { providerMaps ->
            SimplifiedSubtitleStream.createFromProviders(providerMaps.map { SimplifiedSubtitleStream(it, file) }, file)
        }

        return MediaAnalysisResult(
            mediaFile, videoStreams, audioStreams, subtitleStreams
        )
    }
}
