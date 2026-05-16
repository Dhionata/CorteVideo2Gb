package mp4.converter

import audio.flac.AudioStreamToFlac
import data.MediaAnalyser
import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.timeCalculator.TimeCalculator
import java.io.File
import org.slf4j.LoggerFactory
import video.combine.VideoFlacCombiner

/**
 * FFmpeg-based implementation of the [ConverterMp4] interface.
 *
 * This class ensures a media file is properly packaged into an MP4 container.
 * It identifies unsupported video codecs (e.g., WMV, VC-1) and re-encodes them if necessary.
 * It also identifies unsupported audio codecs and converts them to a compatible format (FLAC)
 * before multiplexing the streams into the final MP4 file.
 *
 * @property commandRunner Service used to execute external FFmpeg commands.
 * @property audioStreamToFlac Service used to convert unsupported audio tracks to FLAC.
 * @property videoFlacCombiner Service used to re-encode unsupported video tracks alongside FLAC audio.
 * @property fileUtilities Utility class for generating unique output filenames.
 * @property mediaAnalyser Service used to re-analyze the final output file.
 * @property timeCalculator Utility used to parse durations for progress tracking.
 */
class FfmpegConverterMp4(
    private val commandRunner: CommandRunner,
    private val audioStreamToFlac: AudioStreamToFlac,
    private val videoFlacCombiner: VideoFlacCombiner,
    private val fileUtilities: FileUtilities,
    private val mediaAnalyser: MediaAnalyser,
    private val timeCalculator: TimeCalculator,
) : ConverterMp4 {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegConverterMp4::class.java)
    }

    private val unsupportedVideoCodecInMp4 = listOf("wmv3", "vc1", "msmpeg4v3")
    private val supportedAudioCodecs = setOf(
        "aac", "mp3", "ac3", "eac3", "alac", "opus", "mp2",
        "pcm_s16le", "pcm_s24le", "amr_nb", "amr_wb", "flac", "dts"
    )

    /**
     * Converts the provided media file to an MP4 container, handling necessary re-encoding.
     *
     * @param file The original media file to convert.
     * @return A [Pair] containing the resulting MP4 [File] and its updated [MediaAnalysisResult].
     */
    override fun convertToMp4(
        file: File,
    ): Pair<File, MediaAnalysisResult> {
        logger.info("Starting MP4 conversion process for: ${file.name}")

        val analysisResult = mediaAnalyser.analyse(file)
        val unsupportedAudioStreams = analysisResult.audioStreams.filter {
            it.codec?.lowercase() !in supportedAudioCodecs
        }

        if (file.extension.equals("mp4", ignoreCase = true) && unsupportedAudioStreams.isEmpty()) {
            logger.info("File is already a compatible MP4. No conversion needed.")
            return Pair(file, analysisResult)
        }

        logger.info("File requires conversion. Extension: ${file.extension}, Has unsupported audio: ${unsupportedAudioStreams.isNotEmpty()}")

        val finalOutputFile = prepareOutputFile(file)
        val flacFiles = audioStreamToFlac.convertToFlac(unsupportedAudioStreams, file)
        if (flacFiles.isNotEmpty()) {
            logger.info("Created ${flacFiles.size} temporary FLAC files for unsupported audio streams.")
        }

        val videoStream = analysisResult.videoStreams.firstOrNull()
        val videoCodec = videoStream?.codec

        val needsVideoReencoding = videoCodec?.lowercase() in unsupportedVideoCodecInMp4
        val sourceFileForMuxing = if (needsVideoReencoding) {
            logger.warn("Unsupported video codec '$videoCodec' found in '${file.name}'. Re-encoding video stream.")
            videoFlacCombiner.combine(file, flacFiles, analysisResult)
        } else {
            logger.info("Video codec '$videoCodec' is compatible. Video stream will be copied.")
            file
        }

        logger.info("Final source file for muxing: ${sourceFileForMuxing.name}")

        val ffmpegCommand = buildFfmpegCommand(sourceFileForMuxing, analysisResult, flacFiles, finalOutputFile)
        logger.info("Executing final muxing command to create '${finalOutputFile.name}'.")

        val totalDuration = analysisResult.mediaFile.duration?.let { timeCalculator.parseTimeToSeconds(it) }
        commandRunner.runCommand(ffmpegCommand, totalDuration = totalDuration)

        logger.info("Successfully converted '${file.name}' to '${finalOutputFile.name}'.")

        val newAnalysisResult = mediaAnalyser.analyse(finalOutputFile)
        return Pair(finalOutputFile, newAnalysisResult)
    }

    private fun prepareOutputFile(inputFile: File): File {
        val baseOutputFile = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")
        return fileUtilities.generateUniqueFileName(baseOutputFile).also {
            logger.info("Prepared unique output file path: ${it.absolutePath}")
        }
    }

    private fun buildFfmpegCommand(
        inputFile: File,
        analysisResult: MediaAnalysisResult,
        flacFiles: Map<String, File>,
        finalOutputFile: File,
    ): Array<String> {
        logger.info("Building FFmpeg command for muxing.")
        val ffmpegCommand = mutableListOf("ffmpeg", "-hide_banner", "-i", inputFile.path)

        val uniqueFlacFiles = flacFiles.values.distinct()
        uniqueFlacFiles.forEach { file ->
            ffmpegCommand.add("-i")
            ffmpegCommand.add(file.path)
        }

        ffmpegCommand.addAll(listOf("-map", "0:v"))

        audioStreamToFlac.mapAudioStreams(analysisResult.audioStreams, flacFiles, ffmpegCommand)
        logger.info("Mapped ${analysisResult.audioStreams.size} audio streams.")

        ffmpegCommand.addAll(listOf("-c:v", "copy"))

        analysisResult.audioStreams.forEachIndexed { index, _ ->
            ffmpegCommand.addAll(listOf("-c:a:$index", "copy"))
        }
        logger.info("Set all video and audio streams to be copied.")

        val compatibleSubtitleStreams = analysisResult.subtitleStreams.filter { it.isTextBased }
        if (compatibleSubtitleStreams.isNotEmpty()) {
            logger.info("Found ${compatibleSubtitleStreams.size} compatible subtitle streams to convert.")
            compatibleSubtitleStreams.forEachIndexed { outputSubtitleIndex, subStream ->
                val streamIndex = subStream.index
                if (streamIndex != null) {
                    ffmpegCommand.add("-map")
                    ffmpegCommand.add("0:$streamIndex")
                    ffmpegCommand.add("-c:s:$outputSubtitleIndex")
                    ffmpegCommand.add("mov_text")
                } else {
                    logger.warn("Could not find index for a compatible subtitle stream.")
                }
            }
        } else {
            logger.info("No compatible text-based subtitle streams found to include in the MP4.")
        }

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")
        ffmpegCommand.add(finalOutputFile.path)

        logger.info("Set subtitle codec and metadata mapping.")

        return ffmpegCommand.toTypedArray()
    }
}
