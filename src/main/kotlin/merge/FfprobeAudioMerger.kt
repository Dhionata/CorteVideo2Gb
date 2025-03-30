package merge

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import ui.UserNotifier
import java.io.File
import java.util.logging.Logger

class FfprobeAudioMerger : AudioMerger {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun merge(
        file1: File,
        file2: File,
        commandRunner: CommandRunner,
        userNotifier: UserNotifier,
        setStreams: Set<Streams>,
        audioStreamToFlac: AudioStreamToFlac,
    ) {
        val videoFile = userNotifier.selectVideoStream(file1, file2)

        val audioStreams1 = SimplifiedAudioStream.fromFile(file1, setStreams)
        val audioStreams2 = SimplifiedAudioStream.fromFile(file2, setStreams)

        val selectedStreamsOriginalInfo = userNotifier.selectAudioStreams(audioStreams1, audioStreams2, file1, file2)

        val processedStreamsInfo = processSelectedStreams(
            selectedStreamsOriginalInfo, audioStreamToFlac, commandRunner, setStreams
        )

        val uniqueInputFiles = (listOf(videoFile) + processedStreamsInfo.map { it.inputFile }).distinctBy { it.path }
        val ffmpegCommand = buildFfmpegCommand(videoFile, uniqueInputFiles, processedStreamsInfo)

        val streamTime = setStreams.firstNotNullOf { impl -> impl.getVideoDurationInSeconds(videoFile).takeIf { it > 0.0 } ?: 0.0 }

        commandRunner.runCommand(ffmpegCommand, streamTime)
        logger.info("Merge command executed successfully.")
    }

    override fun convertMapsToCommandForFlacStreams(
        inputFile: File,
        ffmpegCommand: MutableList<String>,
        streams: Set<Streams>,
    ): List<Map<String, String>> {
        val audioStreams = streams.firstNotNullOf { it.getAudioStreams(inputFile) }
        val unsupportedAudioStreams = streams.firstNotNullOf { it.getUnsupportedAudioStreams(inputFile) }

        val streamIndexToFlacFileIndex = unsupportedAudioStreams.mapIndexed { index, (streamIndex, _) ->
            streamIndex to (index + 1)
        }.toMap()

        audioStreams.forEachIndexed { outputIndex, stream ->
            val simplifiedAudioStream = SimplifiedAudioStream(stream)
            val streamIndex = simplifiedAudioStream.index?.toIntOrNull() ?: error("Stream index not found")

            val inputSpecifier = if (streamIndexToFlacFileIndex.containsKey(streamIndex)) {
                val inputIndex = streamIndexToFlacFileIndex[streamIndex]!!
                "$inputIndex:a:0"
            } else {
                "0:$streamIndex"
            }
            ffmpegCommand.add("-map")
            ffmpegCommand.add(inputSpecifier)
        }
        return audioStreams
    }

    private fun processSelectedStreams(
        selectedStreams: List<Pair<File, AudioStream>>,
        audioConverter: AudioStreamToFlac,
        commandRunner: CommandRunner,
        streamsImplementations: Set<Streams>,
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
                    logger.warning("Cannot convert stream without index. Skipping.")
                    return@forEach
                }

                val convertedFile = audioConverter.convertSpecificStreamToFLAC(
                    originalFile, streamIndexToUse, commandRunner, streamsImplementations
                )

                if (convertedFile != null) {
                    fileToUse = convertedFile
                    streamIndexToUse = "0"
                    wasConverted = true
                    logger.info("Conversion successful for original stream ${selectedStream.index}. Using ${fileToUse.name}, stream index $streamIndexToUse.")
                } else {
                    logger.warning("Conversion FAILED for stream ${selectedStream.index}. This stream will be skipped.")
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
                logger.warning("Skipping stream from ${originalFile.name} due to missing index even after processing.")
            }
        }
        logger.info("Finished processing selections. ${processedList.size} streams are ready for merging.")
        return processedList
    }

    private fun buildFfmpegCommand(
        videoFile: File,
        uniqueInputFiles: List<File>,
        processedStreamsInfo: List<ProcessedStreamInfo>,
        fileUtilities: FileUtilities = FileUtilitiesDefault(),
    ): Array<String> {
        val fileToIndexMap = uniqueInputFiles.withIndex().associate { (idx, file) -> file.path to idx }

        val command = mutableListOf("ffmpeg")

        uniqueInputFiles.forEach { file -> command.addAll(listOf("-i", file.path)) }

        val videoInputIndex = fileToIndexMap[videoFile.path] ?: 0
        command.addAll(listOf("-map", "${videoInputIndex}:v"))

        processedStreamsInfo.forEachIndexed { outputAudioIndex, info ->
            val ffmpegInputIndex = fileToIndexMap[info.inputFile.path]

            if (ffmpegInputIndex == null) {
                logger.severe("FATAL: Could not find input index for ${info.inputFile.path}. Aborting command build.")
                throw IllegalStateException("Input index not found for ${info.inputFile.path}")
            }

            val mapSpecifier = "$ffmpegInputIndex:${info.streamIndexInFile}"
            command.addAll(listOf("-map", mapSpecifier))
            logger.info("Mapping audio track $outputAudioIndex: -map $mapSpecifier from ${info.inputFile.name}")
        }

        command.addAll(listOf("-map_metadata", "$videoInputIndex"))

        fileToIndexMap.entries.filter { it.value != videoInputIndex }.sortedBy { it.value }.forEach { (_, index) ->
            command.addAll(listOf("-map_metadata", "$index"))
        }

        command.addAll(listOf("-c", "copy", "-strict", "-2"))

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension} merged.mp4")
        )
        command.add(outputFile.path)

        return command.toTypedArray()
    }
}
