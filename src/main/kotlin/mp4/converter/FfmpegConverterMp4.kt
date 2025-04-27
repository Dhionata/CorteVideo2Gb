package mp4.converter

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.streams.Streams
import video.combine.VideoFlacCombiner
import java.io.File
import java.util.logging.Logger

class FfmpegConverterMp4(
    private val commandRunner: CommandRunner,
    private val audioStreamToFlac: AudioStreamToFlac,
    private val videoFlacCombiner: VideoFlacCombiner,
    private val fileUtilities: FileUtilities,
    private val streamsImplementations: Set<Streams>,
) : ConverterMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    private val unsupportedVideoCodecInMp4 = listOf("wmv3", "vc1")

    override fun convertToMp4(
        file: File,
    ): File {
        if (file.extension == "mp4" && streamsImplementations.firstNotNullOf { it.getUnsupportedAudioStreams(file).isEmpty() }) {
            return file.also {
                logger.info(
                    "The file extension is already ${file.extension} and the streams are supported"
                )
            }
        }

        logger.info("${file.extension} file detected, converting to MP4 with unsupported audio codecs to flac.")

        val finalOutputFile = prepareOutputFile(file)
        val flacFiles = audioStreamToFlac.convertToFlacAllUnsupported(file)

        val finalFile = if (streamsImplementations.firstNotNullOf { it.getVideoStream(file) }.any {
                it.value in unsupportedVideoCodecInMp4
            }) {
            logger.warning("Unsupported Video Codec for ${file.name}\nReencoding")
            videoFlacCombiner.combine(file, flacFiles)
        } else {
            file
        }

        logger.info("finalFile: $finalFile")

        val ffmpegCommand = buildFfmpegCommand(finalFile, flacFiles, finalOutputFile, audioStreamToFlac)

        commandRunner.runCommand(ffmpegCommand)

        return finalOutputFile
    }

    private fun prepareOutputFile(inputFile: File): File {
        val mp4File = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")

        return fileUtilities.generateUniqueFileName(mp4File).also {
            logger.info("Final output file .mp4: $it")
        }
    }

    private fun buildFfmpegCommand(
        inputFile: File, flacFiles: Set<File>, finalOutputFile: File, audioStreamToFlac: AudioStreamToFlac,
    ): Array<String> {
        val ffmpegCommand = mutableListOf<String>("ffmpeg", "-hide_banner", "-i", inputFile.path)

        flacFiles.forEach { file ->
            ffmpegCommand.add("-i")
            ffmpegCommand.add(file.path)
        }

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v")

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:s?")

        val audioStreams = audioStreamToFlac.mapToAudioStream(inputFile, ffmpegCommand)

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add("copy")

        audioStreams.forEach { audioStream ->
            ffmpegCommand.add("-c:a:${audioStream.index}")
            ffmpegCommand.add("copy")
        }

        ffmpegCommand.add("-c:s")
        ffmpegCommand.add("mov_text")

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        ffmpegCommand.add(finalOutputFile.path)

        return ffmpegCommand.toTypedArray()
    }
}
