package video.combine

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.timeCalculator.TimeCalculator
import java.io.File
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider

class FfmpegVideoFlacCombiner(
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
    private val audioStreamToFlac: AudioStreamToFlac,
    private val timeCalculator: TimeCalculator,
) : VideoFlacCombiner {

    override fun combine(videoFile: File, flacFiles: Map<String, File>, analysisResult: data.MediaAnalysisResult): File {
        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(videoFile.parentFile, "${videoFile.nameWithoutExtension}_processed.mp4")
        ).also { it.deleteOnExit() }

        val command = mutableListOf<String>()
        command.add("ffmpeg")
        command.add("-hide_banner")
        command.add("-i")
        command.add(videoFile.path)

        val uniqueFlacFiles = flacFiles.values.distinct()
        uniqueFlacFiles.forEach { command.addAll(listOf("-i", it.path)) }

        command.add("-map")
        command.add("0:s?")

        command.add("-map")
        command.add("0:v")

        audioStreamToFlac.mapAudioStreams(analysisResult.audioStreams, flacFiles, command)

        command.add("-c:v")
        command.add(selectedCodec)

        if (selectedCodec.lowercase() == "av1_nvenc") {
            command.add("-cq:v")
            command.add("0")
        }

        command.add("-b:v")
        command.add("0")
        command.add("-preset")
        command.add("slow")

        analysisResult.audioStreams.forEachIndexed { index, _ ->
            command.add("-c:a:$index")
            command.add("copy")
        }

        command.add("-c:s")
        command.add("mov_text")

        command.add("-map_metadata")
        command.add("0")

        command.add(outputFile.path)

        val totalDuration = analysisResult.mediaFile.duration?.let { timeCalculator.parseTimeToSeconds(it) }
        commandRunner.runCommand(command.toTypedArray(), totalDuration = totalDuration)
        return outputFile
    }
}
