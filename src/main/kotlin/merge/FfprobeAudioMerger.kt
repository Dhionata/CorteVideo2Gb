package merge

import audio.flac.AudioStreamToFlac
import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import data.timeCalculator.TimeCalculator
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

/**
 * FFmpeg and FFprobe-based implementation of the [AudioMerger] interface.
 *
 * This class orchestrates the merging of a selected video stream from one file with multiple user-selected
 * audio streams from two different files. It handles on-the-fly conversion of unsupported audio streams
 * (e.g., PCM in MP4 containers) to FLAC before multiplexing everything into a final output file.
 *
 * @property streamsImplementations Set of stream utilities to check codec compatibility.
 * @property audioStreamToFlac Service responsible for converting unsupported audio streams to FLAC.
 * @property userNotifier Service used to prompt the user to select the primary video and audio streams.
 * @property commandRunner Service used to execute external FFmpeg commands.
 * @property fileUtilities Utility class for managing file operations.
 * @property timeCalculator Utility used to parse durations for progress tracking.
 */
class FfprobeAudioMerger(
    private val streamsImplementations: Set<Streams>,
    private val audioStreamToFlac: AudioStreamToFlac,
    private val userNotifier: UserNotifier,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val timeCalculator: TimeCalculator,
) : AudioMerger {
    companion object {
        private val logger = LoggerFactory.getLogger(FfprobeAudioMerger::class.java)
    }

    /**
     * Executes the merge process using two pre-analyzed media files.
     *
     * It prompts the user to select the base video file and the desired audio tracks, processes
     * any audio tracks that need conversion, and finally executes an FFmpeg command to multiplex
     * them together.
     *
     * @param analysis1 Metadata analysis of the first input file.
     * @param analysis2 Metadata analysis of the second input file.
     * @throws IllegalArgumentException If original file paths are missing from the analysis results.
     */
    override fun merge(
        analysis1: MediaAnalysisResult,
        analysis2: MediaAnalysisResult,
    ) {
        val file1 = analysis1.mediaFile.originalFile ?: throw IllegalArgumentException("Original file not found in analysis result 1.")
        val file2 = analysis2.mediaFile.originalFile ?: throw IllegalArgumentException("Original file not found in analysis result 2.")
        logger.info("Starting merge process for ${file1.name} and ${file2.name} with pre-analyzed data.")

        val videoFile = userNotifier.selectVideoStream(file1, file2)
        logger.info("User selected ${videoFile.name} as the video source.")

        val audioStreams1 = analysis1.audioStreams
        val audioStreams2 = analysis2.audioStreams

        val selectedStreamsOriginalInfo = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        val processedStreamsInfo = processSelectedStreams(
            selectedStreamsOriginalInfo, audioStreamToFlac
        )

        val uniqueInputFiles = (listOf(videoFile) + processedStreamsInfo.map { it.inputFile }).distinctBy { it.path }
        val ffmpegCommand = buildFfmpegCommand(videoFile, uniqueInputFiles, processedStreamsInfo, fileUtilities)

        val duration = if (videoFile.path == file1.path) analysis1.mediaFile.duration else analysis2.mediaFile.duration
        val durationInSeconds = duration?.let { timeCalculator.parseTimeToSeconds(it) }

        val videoStream = if (videoFile.path == file1.path) analysis1.videoStreams.firstOrNull() else analysis2.videoStreams.firstOrNull()
        val totalFrames = videoStream?.frameCount?.toLongOrNull()

        if (durationInSeconds == null && totalFrames == null) {
            logger.warn("Could not determine video duration or frame count for ${videoFile.name}. Progress bar may not be accurate.")
        }

        logger.info("Executing FFmpeg command for merge.")
        commandRunner.runCommand(ffmpegCommand, totalDuration = durationInSeconds, totalFrames = totalFrames)
        logger.info("Merge command executed successfully.")
    }

    private fun processSelectedStreams(
        selectedStreams: List<Pair<File, AudioStream>>,
        audioConverter: AudioStreamToFlac,
    ): List<ProcessedStreamInfo> = runBlocking {
        logger.info("Processing ${selectedStreams.size} selected streams for conversion needs...")

        val deferredProcessedStreams = selectedStreams.map { (originalFile, selectedStream) ->
            async(Dispatchers.IO) {
                val isSupported = streamsImplementations.firstNotNullOf {
                    it.supportedAudioCodecs.contains(selectedStream.codec)
                }
                var fileToUse = originalFile
                var streamIndexToUse = selectedStream.index
                var wasConverted = false

                if (!isSupported) {
                    logger.info("Stream ${selectedStream.index} (${selectedStream.codec}) from ${originalFile.name} requires conversion.")
                    if (streamIndexToUse == null) {
                        logger.warn("Cannot convert stream without index. Skipping.")
                        return@async null
                    }

                    val convertedFile = audioConverter.convertSpecificStreamToFLAC(originalFile, streamIndexToUse)

                    if (convertedFile != null) {
                        fileToUse = convertedFile
                        streamIndexToUse = "0"
                        wasConverted = true
                        logger.info("Conversion successful for original stream ${selectedStream.index}. Using ${fileToUse.name}, stream index $streamIndexToUse.")
                    } else {
                        logger.warn("Conversion FAILED for stream ${selectedStream.index}. This stream will be skipped.")
                        return@async null
                    }
                }

                if (streamIndexToUse != null) {
                    val finalStreamInfoObject = if (wasConverted) {
                        SimplifiedAudioStream(
                            streamIndexToUse,
                            selectedStream.language,
                            "flac",
                            selectedStream.sampleRate,
                            selectedStream.channels,
                            selectedStream.bitrate,
                            selectedStream.title,
                            selectedStream.originalSourceFile
                        )
                    } else {
                        selectedStream
                    }

                    ProcessedStreamInfo(
                        fileToUse, streamIndexToUse, finalStreamInfoObject
                    )
                } else {
                    logger.warn("Skipping stream from ${originalFile.name} due to missing index even after processing.")
                    null
                }
            }
        }

        val processedList = deferredProcessedStreams.awaitAll().filterNotNull()
        logger.info("Finished processing selections. ${processedList.size} streams are ready for merging.")
        return@runBlocking processedList
    }

    private fun buildFfmpegCommand(
        videoFile: File,
        uniqueInputFiles: List<File>,
        processedStreamsInfo: List<ProcessedStreamInfo>,
        fileUtilities: FileUtilities,
    ): Array<String> {
        val fileToIndexMap = uniqueInputFiles.withIndex().associate { (idx, file) -> file.path to idx }

        val command = mutableListOf("ffmpeg")

        command.add("-hide_banner")

        uniqueInputFiles.forEach { file -> command.addAll(listOf("-i", file.path)) }

        val videoInputIndex = fileToIndexMap[videoFile.path] ?: 0
        command.addAll(listOf("-map", "${videoInputIndex}:v"))
        command.addAll(listOf("-c:v", "copy"))
        logger.info("Mapping video: -map ${videoInputIndex}:v:0? -c:v copy")

        processedStreamsInfo.forEachIndexed { outputAudioIndex, (inputFile, streamIndexInFile) ->
            val ffmpegInputIndex = fileToIndexMap[inputFile.path]

            if (ffmpegInputIndex == null) {
                logger.error("FATAL: Could not find input index for ${inputFile.path}. Aborting command build.")
                throw IllegalStateException("Input index not found for ${inputFile.path}")
            }

            val mapSpecifier = "$ffmpegInputIndex:${streamIndexInFile}"
            command.addAll(listOf("-map", mapSpecifier))
            command.addAll(listOf("-c:a:$outputAudioIndex", "copy"))
            logger.info("Mapping audio track $outputAudioIndex: -map $mapSpecifier from ${inputFile.name}")
        }

        command.addAll(listOf("-map_metadata", "$videoInputIndex"))

        fileToIndexMap.entries.filter { (_, value) -> value != videoInputIndex }.sortedBy { (_, value) -> value }.forEach { (_, index) ->
            command.addAll(listOf("-map_metadata", "$index"))
        }

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension} merged.${videoFile.extension}")
        )

        command.add("-map")
        command.add("${videoInputIndex}:s?")

        if (outputFile.extension.lowercase() == "mp4" || outputFile.extension.lowercase() == "mov" || outputFile.extension.lowercase() == "m4v") {
            command.addAll(listOf("-c:s", "mov_text"))
            logger.info("Mapping subtitles: -map ${videoInputIndex}:s? -c:s mov_text (for MP4 output)")
        } else {
            command.addAll(listOf("-c:s", "copy"))
            logger.info("Mapping subtitles: -map ${videoInputIndex}:s? -c:s copy")
        }

        command.addAll(listOf("-strict", "-2"))

        command.add(outputFile.path)

        return command.toTypedArray()
    }
}
