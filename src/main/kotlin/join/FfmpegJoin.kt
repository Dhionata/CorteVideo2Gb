package join

import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import java.io.File
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider

class FfmpegJoin(
        private val commandRunner: CommandRunner,
        private val fileUtilities: FileUtilities,
        private val codecsProvider: CodecsProvider,
        private val userNotifier: UserNotifier,
) : Join {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegJoin::class.java)
    }

    override fun joinFiles(analysisResults: List<MediaAnalysisResult>) {
        logger.info("Starting join process for ${analysisResults.size} files using concat filter.")

        if (analysisResults.isEmpty()) {
            logger.warn("Join process cancelled: No files to join.")
            return
        }

        val firstFile =
                analysisResults.first().mediaFile.originalFile
                        ?: throw IllegalArgumentException(
                                "Cannot determine output path, first file is missing from analysis."
                        )

        val outputFile =
                fileUtilities.generateUniqueFileName(
                        File(firstFile.parentFile, "${firstFile.nameWithoutExtension}_joined.mp4")
                )

        val command = mutableListOf("ffmpeg", "-hide_banner")

        analysisResults.forEach { command.addAll(listOf("-i", it.mediaFile.originalFile!!.path)) }

        val filterComplex = StringBuilder()
        val videoStreams = StringBuilder()
        val audioStreams = StringBuilder()

        var hasGeneratedSilence = false

        analysisResults.forEachIndexed { index, result ->
            videoStreams.append("[$index:v:0]")

            if (result.audioStreams.isNotEmpty()) {
                audioStreams.append("[$index:a:0]")
            } else {
                if (!hasGeneratedSilence) {
                    // Add anullsrc input if not already added
                    // We need to add it to the command inputs as well, but since we are iterating,
                    // we might need to restructure how inputs are added or add it as a separate
                    // input at the end
                    // However, a simpler approach for filter complex is to use anullsrc filter
                    // directly if possible,
                    // or add it as an input once.

                    // Better approach: Add anullsrc as the last input if any file needs silence.
                    // But we are in a loop. Let's change strategy:
                    // 1. Check if ANY file needs silence.
                    // 2. If so, add anullsrc as an input.
                    // 3. Use that input index for files without audio.
                }
            }
        }

        // Revised strategy implementation below
        val needsSilence = analysisResults.any { it.audioStreams.isEmpty() }
        val silenceInputIndex = if (needsSilence) analysisResults.size else -1

        if (needsSilence) {
            command.addAll(
                    listOf("-f", "lavfi", "-i", "anullsrc=channel_layout=stereo:sample_rate=44100")
            )
        }

        analysisResults.forEachIndexed { index, result ->
            videoStreams.append("[$index:v:0]")
            if (result.audioStreams.isNotEmpty()) {
                audioStreams.append("[$index:a:0]")
            } else {
                audioStreams.append("[$silenceInputIndex:a:0]")
            }
        }

        filterComplex.append(videoStreams)
        filterComplex.append(audioStreams)
        filterComplex.append("concat=n=${analysisResults.size}:v=1:a=1[outv][outa]")

        command.add("-filter_complex")
        command.add(filterComplex.toString())

        command.add("-map")
        command.add("[outv]")
        command.add("-map")
        command.add("[outa]")

        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        command.add("-c:v")
        command.add(selectedCodec)

        command.add("-preset")
        command.add("slow")
        command.add("-crf")
        command.add("22")
        command.add("-c:a")
        command.add("aac")
        command.add("-b:a")
        command.add("192k")

        command.add(outputFile.path)

        logger.info("Executing FFmpeg command for joining files.")
        commandRunner.runCommand(command.toTypedArray())
        logger.info("Join process completed. Output file: ${outputFile.path}")
    }
}
