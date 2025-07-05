package merge

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import java.io.File

class FfprobeAudioMerger(
    private val streamsImplementations: Set<Streams>,
    private val audioStreamToFlac: AudioStreamToFlac,
    private val userNotifier: UserNotifier,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
) : AudioMerger {
    companion object {
        private val logger = LoggerFactory.getLogger(FfprobeAudioMerger::class.java)
    }

    override fun merge(
        file1: File,
        file2: File,
    ) {
        val videoFile = userNotifier.selectVideoStream(file1, file2)

        val audioStreams1 = SimplifiedAudioStream.fromFile(file1, streamsImplementations)
        val audioStreams2 = SimplifiedAudioStream.fromFile(file2, streamsImplementations)

        val selectedStreamsOriginalInfo = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        val processedStreamsInfo = processSelectedStreams(
            selectedStreamsOriginalInfo, audioStreamToFlac
        )

        val uniqueInputFiles = (listOf(videoFile) + processedStreamsInfo.map { it.inputFile }).distinctBy { it.path }
        val ffmpegCommand = buildFfmpegCommand(videoFile, uniqueInputFiles, processedStreamsInfo, fileUtilities)

        commandRunner.runCommand(ffmpegCommand)
        logger.info("Merge command executed successfully.")
    }

    private fun processSelectedStreams(
        selectedStreams: List<Pair<File, AudioStream>>,
        audioConverter: AudioStreamToFlac,
    ): List<ProcessedStreamInfo> {

        logger.info("Processing ${selectedStreams.size} selected streams for conversion needs...")
        val processedList = mutableListOf<ProcessedStreamInfo>()

        selectedStreams.forEach { (originalFile, selectedStream) ->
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
                    return@forEach
                }

                val convertedFile = audioConverter.convertSpecificStreamToFLAC(originalFile, streamIndexToUse)

                if (convertedFile != null) {
                    fileToUse = convertedFile
                    streamIndexToUse = "0"
                    wasConverted = true
                    logger.info("Conversion successful for original stream ${selectedStream.index}. Using ${fileToUse.name}, stream index $streamIndexToUse.")
                } else {
                    logger.warn("Conversion FAILED for stream ${selectedStream.index}. This stream will be skipped.")
                    return@forEach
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

                processedList.add(
                    ProcessedStreamInfo(
                        fileToUse, streamIndexToUse, finalStreamInfoObject
                    )
                )
            } else {
                logger.warn("Skipping stream from ${originalFile.name} due to missing index even after processing.")
            }
        }
        logger.info("Finished processing selections. ${processedList.size} streams are ready for merging.")
        return processedList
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

        processedStreamsInfo.forEachIndexed { outputAudioIndex, info ->
            val ffmpegInputIndex = fileToIndexMap[info.inputFile.path]

            if (ffmpegInputIndex == null) {
                logger.error("FATAL: Could not find input index for ${info.inputFile.path}. Aborting command build.")
                throw IllegalStateException("Input index not found for ${info.inputFile.path}")
            }

            val mapSpecifier = "$ffmpegInputIndex:${info.streamIndexInFile}"
            command.addAll(listOf("-map", mapSpecifier))
            command.addAll(listOf("-c:a:$outputAudioIndex", "copy"))
            logger.info("Mapping audio track $outputAudioIndex: -map $mapSpecifier from ${info.inputFile.name}")
        }

        command.addAll(listOf("-map_metadata", "$videoInputIndex"))

        fileToIndexMap.entries.filter { it.value != videoInputIndex }.sortedBy { it.value }.forEach { (_, index) ->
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
