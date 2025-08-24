package mp4.converter

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import java.io.File
import org.slf4j.LoggerFactory
import video.combine.VideoFlacCombiner

class FfmpegConverterMp4(
    private val commandRunner: CommandRunner,
    private val audioStreamToFlac: AudioStreamToFlac,
    private val videoFlacCombiner: VideoFlacCombiner,
    private val fileUtilities: FileUtilities,
    private val streamsImplementations: Set<Streams>,
) : ConverterMp4 {
    companion object {
        private val logger = LoggerFactory.getLogger(FfmpegConverterMp4::class.java)
    }

    private val unsupportedVideoCodecInMp4 = listOf("wmv3", "vc1", "msmpeg4v3")

    override fun convertToMp4(
        file: File,
    ): File {
        logger.info("Starting MP4 conversion process for: ${file.name}")

        val hasUnsupportedAudio = streamsImplementations.any { it.getUnsupportedAudioStreams(file).isNotEmpty() }
        if (file.extension.equals("mp4", ignoreCase = true) && !hasUnsupportedAudio) {
            logger.info("File is already a compatible MP4. No conversion needed.")
            return file
        }

        logger.info("File requires conversion. Extension: ${file.extension}, Has unsupported audio: $hasUnsupportedAudio")

        val finalOutputFile = prepareOutputFile(file)
        val flacFiles = audioStreamToFlac.convertToFlacAllUnsupported(file)
        if (flacFiles.isNotEmpty()) {
            logger.info("Created ${flacFiles.size} temporary FLAC files for unsupported audio streams.")
        }

        val videoStream = streamsImplementations.firstNotNullOfOrNull { runCatching { it.getVideoStream(file) }.getOrNull() }
        val videoCodec = videoStream?.get("codec_name") ?: videoStream?.get("Format")

        val needsVideoReencoding = videoCodec in unsupportedVideoCodecInMp4
        val sourceFileForMuxing = if (needsVideoReencoding) {
            logger.warn("Unsupported video codec '$videoCodec' found in '${file.name}'. Re-encoding video stream.")
            videoFlacCombiner.combine(file, flacFiles)
        } else {
            logger.info("Video codec '$videoCodec' is compatible. Video stream will be copied.")
            file
        }

        logger.info("Final source file for muxing: ${sourceFileForMuxing.name}")

        val ffmpegCommand = buildFfmpegCommand(sourceFileForMuxing, flacFiles, finalOutputFile)
        logger.info("Executing final muxing command to create '${finalOutputFile.name}'.")
        commandRunner.runCommand(ffmpegCommand)

        logger.info("Successfully converted '${file.name}' to '${finalOutputFile.name}'.")
        return finalOutputFile
    }

    private fun prepareOutputFile(inputFile: File): File {
        val baseOutputFile = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")
        return fileUtilities.generateUniqueFileName(baseOutputFile).also {
            logger.info("Prepared unique output file path: ${it.absolutePath}")
        }
    }

    private fun buildFfmpegCommand(
        inputFile: File, flacFiles: Set<File>, finalOutputFile: File,
    ): Array<String> {
        logger.info("Building FFmpeg command for muxing.")
        val ffmpegCommand = mutableListOf("ffmpeg", "-hide_banner", "-i", inputFile.path)

        flacFiles.forEach { file ->
            ffmpegCommand.add("-i")
            ffmpegCommand.add(file.path)
        }

        ffmpegCommand.addAll(listOf("-map", "0:v", "-map", "0:s?"))

        val audioStreams = audioStreamToFlac.mapToAudioStream(inputFile, ffmpegCommand)
        logger.info("Mapped ${audioStreams.size} audio streams.")

        ffmpegCommand.addAll(listOf("-c:v", "copy"))

        audioStreams.forEachIndexed { index, _ ->
            ffmpegCommand.addAll(listOf("-c:a:$index", "copy"))
        }
        logger.info("Set all video and audio streams to be copied.")

        ffmpegCommand.addAll(listOf("-c:s", "mov_text", "-map_metadata", "0", finalOutputFile.path))
        logger.info("Set subtitle codec and metadata mapping.")

        return ffmpegCommand.toTypedArray()
    }
}
