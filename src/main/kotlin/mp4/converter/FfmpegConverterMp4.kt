package mp4.converter

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import video.codecs.VideoCodec
import java.io.File
import java.util.logging.Logger

class FfmpegConverterMp4 : ConverterMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    private val unsupportedVideoCodecInMp4 = listOf("wmv3", "vc1")

    override fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner,
        setStreams: Set<Streams>,
        audioStreamToFlac: AudioStreamToFlac,
        videoCodec: VideoCodec,
    ): File {
        if (inputFile.extension == "mp4" && setStreams.firstNotNullOf { it.getUnsupportedAudioStreams(inputFile).isEmpty() }) {
            return inputFile.also {
                logger.info(
                    "The file extension is already ${inputFile.extension} and the streams are supported"
                )
            }
        }

        logger.info("${inputFile.extension} file detected, converting to MP4 with unsupported audio codecs to flac.")

        val finalOutputFile = prepareOutputFile(inputFile)
        val flacFiles = audioStreamToFlac.convertToFlacAllUnsupported(inputFile, commandRunner)

        val finalFile = if (setStreams.firstNotNullOf { it.getVideoStream(inputFile) }.any {
                it.value in unsupportedVideoCodecInMp4
            }) {
            logger.warning("Unsupported Video Codec for ${inputFile.name}\nReencoding")
            videoCodec.reencode(inputFile, flacFiles)
        } else {
            inputFile
        }

        logger.info("finalFile: $finalFile")

        val ffmpegCommand = buildFfmpegCommand(finalFile, flacFiles, setStreams, finalOutputFile, audioStreamToFlac)

        val streamsImplementations = setOf<Streams>(FfprobeStreams(), MediainfoStreams())

        val streamTime = streamsImplementations.firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(finalFile).takeIf { it != 0.0 }
        }

        commandRunner.runCommand(ffmpegCommand, streamTime)

        return finalOutputFile
    }

    private fun prepareOutputFile(inputFile: File, fileUtilities: FileUtilities = FileUtilitiesDefault()): File {
        val mp4File = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")

        return fileUtilities.generateUniqueFileName(mp4File).also {
            logger.info("Final output file .mp4: $it")
        }
    }

    private fun buildFfmpegCommand(
        inputFile: File, flacFiles: Set<File>, setStreams: Set<Streams>, finalOutputFile: File, audioStreamToFlac: AudioStreamToFlac,
    ): Array<String> {
        val ffmpegCommand = mutableListOf<String>("ffmpeg", "-i", inputFile.path)

        flacFiles.forEach { file ->
            ffmpegCommand.add("-i")
            ffmpegCommand.add(file.path)
        }

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v")

        val audioStreams = audioStreamToFlac.mapToAudioStream(inputFile, ffmpegCommand, setStreams)

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add("copy")

        audioStreams.forEach { audioStream ->
            ffmpegCommand.add("-c:a:${audioStream.index}")
            ffmpegCommand.add("copy")
        }

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        ffmpegCommand.add("-sn")

        ffmpegCommand.add(finalOutputFile.path)

        return ffmpegCommand.toTypedArray()
    }
}
