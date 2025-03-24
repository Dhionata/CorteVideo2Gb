package audio.adjust

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.SimplifiedAudioStream
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File
import java.util.*
import java.util.logging.Logger

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val messages: ResourceBundle = Message().messages,
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : AudioAdjustment {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun adjustAudio(file: File) {
        val simplifiedAudioStream = SimplifiedAudioStream.fromFile(file)

        val adjustmentData: AudioAdjustmentData? = userNotifier.adjustAudioStreams(listOf(simplifiedAudioStream))

        if (adjustmentData == null) {
            logger.info("User canceled the audio adjustment.")
            return
        }

        adjustmentData.selectedStreams.ifEmpty {
            userNotifier.showWarning(messages.getString("nenhum_audio_selecionado"))
            return
        }

        executeAdjustment(adjustmentData, file)
    }

    private fun executeAdjustment(
        adjustmentData: AudioAdjustmentData,
        file: File,
    ) {
        val selectedStreamIndexes = adjustmentData.selectedStreams

        selectedStreamIndexes.ifEmpty {
            logger.warning("No audio stream selected for adjustment.")
            return
        }

        val inputFile = file.absolutePath
        val outputFile = fileUtilities.generateUniqueFileName(file).absolutePath

        val itsOffSetValue = if (adjustmentData.isAdvance) -adjustmentData.adjustmentValue else adjustmentData.adjustmentValue

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-copyts")
        command.add("-i")
        command.add(inputFile)
        command.add("-itsoffset")
        command.add(itsOffSetValue.toString())
        command.add("-i")
        command.add(inputFile)

        command.add("-map")
        command.add("0:v")

        selectedStreamIndexes.forEach { audioStream ->
            if (!audioStream.index.isNullOrBlank()) {
                command.add("-map")
                command.add("0:${audioStream.index}")
            }
        }

        command.add("-c")
        command.add("copy")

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
