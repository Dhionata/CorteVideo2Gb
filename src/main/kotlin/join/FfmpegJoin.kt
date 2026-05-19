package join

import data.MediaAnalysisResult
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import java.io.File
import org.slf4j.LoggerFactory
import ui.userNotifier.UserNotifier
import video.codecs.CodecsProvider

/**
 * FFmpeg-based implementation of the [Join] interface.
 *
 * This class provides two strategies for joining media files:
 * 1. Fast Copy (Concat Demuxer): If all input files share the same codecs, resolution, and framerate.
 * 2. Re-encoding (Filter Complex): If input files differ, it generates a complex filter graph to scale
 *    and unify them, prompting the user for a target video codec.
 *
 * @property commandRunner Service used to execute external FFmpeg commands.
 * @property fileUtilities Utility class for generating unique output filenames.
 * @property codecsProvider Service used to list available codecs when re-encoding is necessary.
 * @property userNotifier Service to interact with the user for codec selection.
 */
class FfmpegJoin(
    private val commandRunner: CommandRunner,
    private val fileUtilities: FileUtilities,
    private val codecsProvider: CodecsProvider,
    private val userNotifier: UserNotifier,
) : Join {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegJoin::class.java)
    }

    /**
     * Executes the joining process for the provided list of pre-analyzed media files.
     *
     * @param analysisResults A list containing the metadata analysis for each file to be joined.
     * @throws IllegalArgumentException If the list is empty or the first file's path is missing.
     */
    override fun joinFiles(analysisResults: List<MediaAnalysisResult>) {
        logger.info("Starting join process for ${analysisResults.size} files.")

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

        if (canUseConcatDemuxer(analysisResults)) {
            logger.info("All files are compatible. Using concat demuxer (fast copy).")
            joinUsingDemuxer(analysisResults, outputFile)
        } else {
            logger.info("Files are not compatible. Using filter_complex (re-encoding).")
            joinUsingFilterComplex(analysisResults, outputFile)
        }
    }

    private fun canUseConcatDemuxer(analysisResults: List<MediaAnalysisResult>): Boolean {
        if (analysisResults.size <= 1) return true

        val firstAnalysis = analysisResults.first()
        val firstVideoCodec = firstAnalysis.videoStreams.firstOrNull()?.codec
        val firstAudioCodec = firstAnalysis.audioStreams.firstOrNull()?.codec
        val firstWidth = firstAnalysis.videoStreams.firstOrNull()?.width
        val firstHeight = firstAnalysis.videoStreams.firstOrNull()?.height
        val firstFrameRate = firstAnalysis.videoStreams.firstOrNull()?.frameRate

        for (i in 1 until analysisResults.size) {
            val analysis = analysisResults[i]
            if (analysis.videoStreams.firstOrNull()?.codec != firstVideoCodec) return false
            if (analysis.audioStreams.firstOrNull()?.codec != firstAudioCodec) return false
            if (analysis.videoStreams.firstOrNull()?.width != firstWidth) return false
            if (analysis.videoStreams.firstOrNull()?.height != firstHeight) return false
            if (analysis.videoStreams.firstOrNull()?.frameRate != firstFrameRate) return false
            // For a robust concat demuxer, we ensure at least resolution, framerate and codecs match.
        }
        return true
    }


    private fun joinUsingDemuxer(analysisResults: List<MediaAnalysisResult>, outputFile: File) {
        val listFile = File(outputFile.parentFile, "files_to_join.txt")

        val listContent = buildString {
            analysisResults.forEach { result ->
                // FFmpeg concat demuxer format: file '/path/to/file'
                // Replace backslashes with forward slashes for cross-platform compatibility
                // and escape single quotes since single quotes wrap the path in the demuxer file.
                val filePath = result.mediaFile.originalFile!!.absolutePath
                    .replace("\\", "/")
                    .replace("'", "\\'")
                appendLine("file '$filePath'")
            }
        }
        listFile.writeText(listContent)

        try {
            val command = mutableListOf("ffmpeg", "-hide_banner")
            command.addAll(
                listOf(
                    "-f",
                    "concat",
                    "-safe",
                    "0",
                    "-i",
                    listFile.absolutePath,
                    "-c",
                    "copy",
                    outputFile.absolutePath
                )
            )

            logger.info("Executing FFmpeg command for joining files using concat demuxer.")
            commandRunner.runCommand(command.toTypedArray())
            logger.info("Join process completed using concat demuxer. Output file: ${outputFile.path}")
        } finally {
            if (listFile.exists() && !listFile.delete()) {
                logger.warn("Failed to delete temporary concat list {}", listFile.absolutePath)
            }
        }
    }

    private fun joinUsingFilterComplex(analysisResults: List<MediaAnalysisResult>, outputFile: File) {
        val command = mutableListOf("ffmpeg", "-hide_banner")

        analysisResults.forEach { (mediaFile) -> command.addAll(listOf("-i", mediaFile.originalFile!!.path)) }

        val needsSilence = analysisResults.any { it.audioStreams.isEmpty() }

        if (needsSilence) {
            command.addAll(
                listOf("-f", "lavfi", "-i", "anullsrc=channel_layout=stereo:sample_rate=44100")
            )
        }

        command.add("-filter_complex")
        command.add(buildFilterComplex(analysisResults, needsSilence))

        command.add("-map")
        command.add("[outv]")
        command.add("-map")
        command.add("[outa]")

        val availableCodecs = codecsProvider.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        command.add("-c:v")
        command.add(selectedCodec)

        command.add("-preset")
        command.add("medium")
        command.add("-crf")
        command.add("22")
        command.add("-c:a")
        command.add("aac")
        command.add("-b:a")
        command.add("192k")

        command.add(outputFile.path)

        logger.info("Executing FFmpeg command for joining files using filter_complex.")
        commandRunner.runCommand(command.toTypedArray())
        logger.info("Join process completed using filter_complex. Output file: ${outputFile.path}")
    }

    internal fun buildFilterComplex(
        analysisResults: List<MediaAnalysisResult>,
        needsSilence: Boolean = analysisResults.any { it.audioStreams.isEmpty() },
    ): String {
        val silenceInputIndex = if (needsSilence) analysisResults.size else -1
        val videoStreams = StringBuilder()
        val audioStreams = StringBuilder()

        analysisResults.forEachIndexed { index, result ->
            videoStreams.append("[$index:v:0]")
            if (result.audioStreams.isNotEmpty()) {
                audioStreams.append("[$index:a:0]")
            } else {
                audioStreams.append("[$silenceInputIndex:a:0]")
            }
        }

        return buildString {
            append(videoStreams)
            append(audioStreams)
            append("concat=n=${analysisResults.size}:v=1:a=1[outv][outa]")
        }
    }
}
