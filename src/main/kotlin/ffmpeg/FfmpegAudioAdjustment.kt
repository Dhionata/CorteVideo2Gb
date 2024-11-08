package ffmpeg

import data.AudioAdjustmentData
import data.CommandRunnerImp
import data.FileUtilitiesDefault
import data.Message
import ffprobe.FfprobeMkvToMp4
import ffprobe.FfprobeStreams
import interfaces.AudioAdjustment
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.MkvToMp4
import interfaces.Streams
import ui.JOptionPaneUserNotifier
import ui.interfaces.UserNotifier
import java.io.File
import java.util.ResourceBundle
import java.util.logging.Logger

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val messages: ResourceBundle = Message().messages,
    private val stream: Streams = FfprobeStreams(),
    private val commandRunner: CommandRunner = CommandRunnerImp(),
    private val mkvToMp4: MkvToMp4 = FfprobeMkvToMp4(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : AudioAdjustment {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun audioAdjustment(file: File) {
        var tempFile = file

        if (stream.getUnsupportedAudioStreams(file).isNotEmpty()) {
            tempFile = mkvToMp4.convertToMp4(file)
        }

        val allStreams = stream.getAudioStreams(tempFile)

        if (allStreams.isEmpty()) {
            userNotifier.showError(messages.getString("nenhum_fluxo_de_audio"))
            return
        }

        val adjustmentData: AudioAdjustmentData? = userNotifier.adjustAudioStreams(allStreams)

        if (adjustmentData == null) {
            logger.info("User canceled the audio adjustment.")
            return
        }

        val (selectedStreams, adjustmentValue, isAdvance) = adjustmentData

        if (selectedStreams.isEmpty()) {
            userNotifier.showWarning(messages.getString("nenhum_audio_selecionado"))
            return
        }

        executeAdjustment(stream, selectedStreams, adjustmentValue, isAdvance, tempFile)
    }

    private fun executeAdjustment(
        stream: Streams,
        selectedStreams: List<Map<String, String>>,
        adjustmentValue: Double,
        isAdvance: Boolean,
        file: File,
    ) {
        val selectedStreamIndexes = selectedStreams.map { it["index"] ?: "" }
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
        if (videoStream.isEmpty()) {
            logger.warning("No video stream found in the file.")
            userNotifier.showError(messages.getString("nenhum_fluxo_de_video"))
            return
        }
        val videoStreamIndex = videoStream["index"] ?: ""
        if (videoStreamIndex.isNotEmpty()) {
            command.add("-map")
            command.add("0:$videoStreamIndex")
        } else {
            logger.warning("Video stream index is empty.")
        }

        val audioStreams = stream.getAudioStreams(file)
        val allAudioStreamIndexes = audioStreams.map { it["index"] ?: "" }

        val nonAdjustedIndexes = allAudioStreamIndexes.filter { !selectedStreamIndexes.contains(it) }
        nonAdjustedIndexes.forEach { index ->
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

        commandRunner.runCommand(
            command.toTypedArray(),
            stream.getDuration(file)
        )
    }
}
