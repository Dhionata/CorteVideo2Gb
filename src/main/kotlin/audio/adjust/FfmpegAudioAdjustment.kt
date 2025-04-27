package audio.adjust

import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import data.streams.audio.AudioStream
import data.streams.audio.SimplifiedAudioStream
import ui.userNotifier.UserNotifier
import java.io.File
import java.util.*

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier,
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val streamsImplementations: Set<Streams>,
    private val messages: ResourceBundle,
) : AudioAdjustment {

    override fun adjustAudio(file: File) {
        val audioStreams = SimplifiedAudioStream.fromFile(file, streamsImplementations)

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
        command.add("-hide_banner")
        command.add("-i")
        command.add(inputFile)

        val filterComplexParts = mutableListOf<String>()
        val adjustedStreamLabels = mutableMapOf<String, String>()

        allAudioStreams.forEach { streamDetail ->
            val streamIndex = streamDetail.index
            if (streamIndex != null && selectedStreamOriginalIndexes.contains(streamIndex)) {
                val filterOutputTag = "a${streamIndex}_adj"
                filterComplexParts.add("[0:$streamIndex]asetpts='$ptsExpression'[$filterOutputTag]")
                adjustedStreamLabels[streamIndex] = filterOutputTag
            }
        }

        if (filterComplexParts.isNotEmpty()) {
            command.add("-filter_complex")
            command.add(filterComplexParts.joinToString(";"))
        }

        command.add("-map")
        command.add("0:v:0?")
        command.add("-c:v")
        command.add("copy")

        var outputAudioIndex = 0
        allAudioStreams.forEach { streamDetail ->
            val streamIndex = streamDetail.index
            if (streamIndex != null) {
                if (adjustedStreamLabels.containsKey(streamIndex)) {
                    val filterLabel = adjustedStreamLabels[streamIndex]!!
                    command.add("-map")
                    command.add("[$filterLabel]")
                    command.add("-c:a:$outputAudioIndex")
                    command.add("flac")
                } else {
                    command.add("-map")
                    command.add("0:$streamIndex")
                    command.add("-c:a:$outputAudioIndex")
                    command.add("copy")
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

        commandRunner.runCommand(command.toTypedArray())
    }
}
