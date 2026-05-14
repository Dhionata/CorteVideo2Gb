package audio.adjust

import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.audio.AudioStream
import data.timeCalculator.TimeCalculator
import java.io.File
import java.util.*
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val timeCalculator: TimeCalculator,
    private val messages: ResourceBundle,
) : AudioAdjustment {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegAudioAdjustment::class.java)
    }

    override fun adjustAudio(analysisResult: MediaAnalysisResult) {
        val file = analysisResult.mediaFile.originalFile ?: throw IllegalArgumentException("Original file not found in analysis result.")
        val audioStreams = analysisResult.audioStreams
        logger.info("Starting audio adjustment for ${file.name} with ${audioStreams.size} pre-analyzed audio streams.")

        val adjustmentData: AudioAdjustmentData = userNotifier.adjustAudioStreams(audioStreams)

        if (adjustmentData.selectedStreams.isEmpty()) {
            logger.warn("No audio streams were selected for adjustment.")
            userNotifier.showWarning(messages.getString("nenhum_audio_selecionado"))
            return
        }

        val durationInSeconds = analysisResult.mediaFile.duration?.let { timeCalculator.parseTimeToSeconds(it) }
        if (durationInSeconds == null) {
            logger.warn("Could not determine video duration for ${file.name}. Progress bar may not be accurate.")
        }

        executeAdjustment(adjustmentData, file, audioStreams, durationInSeconds)
    }

    private fun executeAdjustment(
        adjustmentData: AudioAdjustmentData,
        file: File,
        allAudioStreams: List<AudioStream>,
        durationInSeconds: Double?,
    ) {
        val selectedStreamOriginalIndexes = adjustmentData.selectedStreams.mapNotNull { it.index }.toSet()
        logger.info("Executing adjustment for stream indexes: $selectedStreamOriginalIndexes")

        val inputFile = file.path
        val outputFile = fileUtilities.generateUniqueFileName(file).path

        val adjustmentValue = adjustmentData.adjustmentValue
        val offsetSign = if (adjustmentData.isAdvance) "-" else ""
        val offsetValue = "$offsetSign$adjustmentValue"
        logger.debug("Generated offset value: $offsetValue")

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-hide_banner")

        allAudioStreams.forEach { streamDetail ->
            val streamIndex = streamDetail.index
            if (streamIndex != null && selectedStreamOriginalIndexes.contains(streamIndex)) {
                command.add("-itsoffset")
                command.add(offsetValue)
            }
            command.add("-i")
            command.add(inputFile)
        }

        command.add("-map")
        command.add("0:v:0?")
        command.add("-c:v")
        command.add("copy")

        var outputAudioIndex = 0
        allAudioStreams.forEach { streamDetail ->
            val streamIndex = streamDetail.index
            if (streamIndex != null) {
                if (selectedStreamOriginalIndexes.contains(streamIndex)) {
                    command.add("-map")
                    command.add("${outputAudioIndex + 1}:$streamIndex")
                    command.add("-c:a:$outputAudioIndex")
                    command.add("copy")
                    logger.debug("Mapping adjusted audio stream ${outputAudioIndex + 1}:$streamIndex to output index $outputAudioIndex (copying).")
                } else {
                    command.add("-map")
                    command.add("0:$streamIndex")
                    command.add("-c:a:$outputAudioIndex")
                    command.add("copy")
                    logger.debug("Mapping original audio stream 0:$streamIndex to output index $outputAudioIndex (copying).")
                }
                outputAudioIndex++
            }
        }

        command.add("-map")
        command.add("0:s?")
        command.add("-c:s")
        command.add("copy")

        command.add("-map")
        command.add("0:d?")
        command.add("-c:d")
        command.add("copy")

        command.add("-map_metadata")
        command.add("0")
        command.add("-avoid_negative_ts")
        command.add("make_zero")

        command.add(outputFile)

        logger.info("Executing FFmpeg command for audio adjustment.")
        commandRunner.runCommand(command.toTypedArray(), totalDuration = durationInSeconds)
        logger.info("Audio adjustment process completed for ${file.name}.")
    }
}
