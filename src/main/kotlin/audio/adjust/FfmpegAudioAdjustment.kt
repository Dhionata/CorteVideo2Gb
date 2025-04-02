package audio.adjust

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File
import java.util.*

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val messages: ResourceBundle = Message().messages,
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : AudioAdjustment {

    override fun adjustAudio(file: File) {
        val audioStreams = SimplifiedAudioStream.fromFile(file)

        val adjustmentData: AudioAdjustmentData = userNotifier.adjustAudioStreams(audioStreams)

        if (adjustmentData.selectedStreams.isEmpty()) {
            userNotifier.showWarning(messages.getString("nenhum_audio_selecionado"))
            return
        }

        executeAdjustment(adjustmentData, file, audioStreams)
    }

    private fun executeAdjustment(
        adjustmentData: AudioAdjustmentData,
        file: File,
        allAudioStreams: List<AudioStream>,
    ) {
        val selectedStreamOriginalIndexes = adjustmentData.selectedStreams.mapNotNull { it.index }.toSet()

        val inputFile = file.path
        val outputFile = fileUtilities.generateUniqueFileName(file).path

        val adjustmentValue = adjustmentData.adjustmentValue
        val offsetSign = if (adjustmentData.isAdvance) "-" else "+"
        val ptsExpression = "PTS${offsetSign}${adjustmentValue}/TB"

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-i")
        command.add(inputFile)

        val filterComplexParts = mutableListOf<String>()
        val mapArgs = mutableListOf<String>()
        val codecArgs = mutableListOf<String>()

        var needsReEncoding = false

        mapArgs.add("-map")
        mapArgs.add("0:v:0?")
        codecArgs.add("-c:v")
        codecArgs.add("copy")

        val audioOutputTags = mutableListOf<String>()

        allAudioStreams.forEach { streamDetail ->
            val streamIndex = streamDetail.index

            if (streamIndex != null) {
                val originalIndexString = streamIndex

                if (selectedStreamOriginalIndexes.contains(originalIndexString)) {
                    val filterOutputTag = "a${originalIndexString}_adj"
                    filterComplexParts.add("[0:$originalIndexString]asetpts='$ptsExpression'[$filterOutputTag]")
                    audioOutputTags.add("[$filterOutputTag]")
                    needsReEncoding = true
                } else {
                    mapArgs.add("-map")
                    mapArgs.add("0:$originalIndexString")
                }
            }
        }

        if (filterComplexParts.isNotEmpty()) {
            command.add("-filter_complex")
            command.add(filterComplexParts.joinToString(";"))

            audioOutputTags.forEach { tag ->
                mapArgs.add("-map")
                mapArgs.add(tag)
            }
        }

        command.addAll(mapArgs)

        codecArgs.add("-c:a")

        if (needsReEncoding) {
            codecArgs.add("flac")
        } else {
            codecArgs.add("copy")
        }

        command.add("-map")
        command.add("0:s?")
        codecArgs.add("-c:s")
        codecArgs.add("copy")

        command.add("-map")
        command.add("0:d?")
        codecArgs.add("-c:d")
        codecArgs.add("copy")

        command.addAll(codecArgs)

        command.add("-map_metadata")
        command.add("0")
        command.add("-avoid_negative_ts")
        command.add("make_zero")

        command.add(outputFile)

        val streamTime = listOf<Streams>(FfprobeStreams(), MediainfoStreams()).firstNotNullOf { streams ->
            streams.getVideoDurationInSeconds(file).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(command.toTypedArray(), streamTime)
    }
}
