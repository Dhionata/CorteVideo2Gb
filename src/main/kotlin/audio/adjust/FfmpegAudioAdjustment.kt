package audio.adjust

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerImp
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.Streams
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File
import java.util.*
import java.util.logging.Logger

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val messages: ResourceBundle = Message().messages,
    private val stream: Streams = FfprobeStreams(),
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : AudioAdjustment {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun adjustAudio(file: File) {
        val audioStreams = stream.getAudioStreams(file).ifEmpty {
            userNotifier.showError(messages.getString("nenhum_fluxo_de_audio"))
            return
        }

        val adjustmentData: AudioAdjustmentData? = userNotifier.adjustAudioStreams(audioStreams)

        if (adjustmentData == null) {
            logger.info("User canceled the audio adjustment.")
            return
        }

        val (selectedStreams, adjustmentValue, isAdvance) = adjustmentData

        if (selectedStreams.isEmpty()) {
            userNotifier.showWarning(messages.getString("nenhum_audio_selecionado"))
            return
        }

        executeAdjustment(stream, selectedStreams, adjustmentValue, isAdvance, file)
    }

    private fun executeAdjustment(
        stream: Streams,
        selectedStreams: List<Map<String, String>>,
        adjustmentValue: Double,
        isAdvance: Boolean,
        file: File,
    ) {
        val selectedStreamIndexes = selectedStreams.mapNotNull { it["index"] }
        if (selectedStreamIndexes.isEmpty()) {
            logger.warning("No audio stream selected for adjustment.")
            return
        }

        val inputFile = file.absolutePath
        val outputFile = fileUtilities.generateUniqueFileName(file).absolutePath

        val itsOffSetValue = if (isAdvance) -adjustmentValue else adjustmentValue

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-copyts")
        command.add("-i")
        command.add(inputFile)
        command.add("-itsoffset")
        command.add(itsOffSetValue.toString())
        command.add("-i")
        command.add(inputFile)

        val videoStream = stream.getVideoStream(file)

        val videoStreamIndex = videoStream["index"] ?: videoStream["@typeorder"] ?: ""

        if (videoStreamIndex.isNotEmpty()) {
            command.add("-map")
            command.add("0:$videoStreamIndex")
        } else {
            logger.warning("Video stream index is empty.")
        }

        val allAudioStreamIndexes = stream.getAudioStreams(file).mapNotNull { it["index"] ?: it["@typeorder"] }

        allAudioStreamIndexes.filter { !selectedStreamIndexes.contains(it) }.forEach { index ->
            if (index.isNotEmpty()) {
                command.add("-map")
                command.add("0:$index")
            }
        }

        selectedStreamIndexes.forEach { index ->
            if (index.isNotEmpty()) {
                command.add("-map")
                command.add("1:$index")
            }
        }

        command.add("-c")
        command.add("copy")

        command.add("-map_metadata")
        command.add("0")

        command.add("-avoid_negative_ts")
        command.add("make_zero")

        command.add(outputFile)

        logger.info("executeAdjustment ffmpeg command: ${command.joinToString(" ")}")

        commandRunner.runCommand(command.toTypedArray(), stream.getDuration(file))
    }
}
