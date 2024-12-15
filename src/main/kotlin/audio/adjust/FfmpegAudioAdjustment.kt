package audio.adjust

import data.Message
import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.StreamsSelectorForAudio
import mp4.converter.ConverterMp4
import mp4.converter.FfmpegConverterMp4
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import java.io.File
import java.util.*
import java.util.logging.Logger

class FfmpegAudioAdjustment(
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val messages: ResourceBundle = Message().messages,
    private val streamsImplementations: Set<Streams> = setOf<Streams>(FfprobeStreams(), MediainfoStreams()),
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
    private val converterMp4: ConverterMp4 = FfmpegConverterMp4(),
) : AudioAdjustment {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun adjustAudio(file: File) {
        val mp4File = converterMp4.convertToMp4(file)

        val streamsSelected = StreamsSelectorForAudio(streamsImplementations).whichStreams(listOf(mp4File))

        val audioStreams = streamsSelected.getAudioStreams(mp4File).ifEmpty {
            userNotifier.showError(messages.getString("nenhum_fluxo_de_audio"))
            return
        }

        val adjustmentData: AudioAdjustmentData? = userNotifier.adjustAudioStreams(audioStreams)

        if (adjustmentData == null) {
            logger.info("User canceled the audio adjustment.")
            return
        }

        if (adjustmentData.selectedStreams.isEmpty()) {
            userNotifier.showWarning(messages.getString("nenhum_audio_selecionado"))
            return
        }

        executeAdjustment(adjustmentData, mp4File)
    }

    private fun executeAdjustment(
        adjustmentData: AudioAdjustmentData,
        file: File,
    ) {
        val selectedStreamIndexes = adjustmentData.selectedStreams.mapNotNull { it["index"] ?: it["@typeorder"] }

        if (selectedStreamIndexes.isEmpty()) {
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

        val allAudioStreamMaps = streamsImplementations.firstNotNullOf { impl ->
            impl.getAudioStreams(file).mapNotNull { it["index"] ?: it["@typeorder"] }
        }

        allAudioStreamMaps.filter { !selectedStreamIndexes.contains(it) }.forEach { index ->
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

        val streamTime = streamsImplementations.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(file).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(command.toTypedArray(), streamTime)
    }
}
