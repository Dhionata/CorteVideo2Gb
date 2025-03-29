package mp4.converter

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.SimplifiedAudioStream
import video.codecs.VideoCodec
import java.io.File
import java.util.logging.Logger

class FfmpegConverterMp4 : ConverterMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    private val unsupportedVideoCodecInMp4 = listOf<String>(
        "wmv3", "vc1"
    )

    override fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner,
        streams: Streams,
        audioStreamToFlac: AudioStreamToFlac,
        videoCodec: VideoCodec,
    ): File {
        if (inputFile.extension == "mp4" && streams.getUnsupportedAudioStreams(inputFile).isEmpty()) {
            return inputFile.also {
                logger.info(
                    "The file extension is already ${inputFile.extension} and the streams are supported"
                )
            }
        }

        logger.info("${inputFile.extension} file detected, converting to MP4 with unsupported audio codecs to flac.")

        val finalOutputFile = prepareOutputFile(inputFile)
        val flacFiles = audioStreamToFlac.convertToFlacAllUnsupported(inputFile, commandRunner)

        val finalFile = if (streams.getVideoStream(inputFile).any {
                it.value in unsupportedVideoCodecInMp4
            }) {
            logger.warning("Unsupported Video Codec for ${inputFile.name}\nReencoding")
            videoCodec.reencode(inputFile, flacFiles)
        } else {
            inputFile
        }

        logger.info("finalFile: $finalFile")

        val ffmpegCommand = buildFfmpegCommand(finalFile, flacFiles, streams, finalOutputFile)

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
        inputFile: File, flacFiles: Set<File>, streams: Streams, finalOutputFile: File,
    ): Array<String> {
        val ffmpegCommand = mutableListOf<String>("ffmpeg", "-i", inputFile.path)

        flacFiles.forEach { file ->
            ffmpegCommand.add("-i")
            ffmpegCommand.add(file.path)
        }

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v")

        val audioStreams = streams.getAudioStreams(inputFile)
        val unsupportedAudioStreams = streams.getUnsupportedAudioStreams(inputFile)

        val streamIndexToFlacFileIndex = unsupportedAudioStreams.mapIndexed { index, (streamIndex, _) ->
            streamIndex to (index + 1)
        }.toMap()

        audioStreams.forEachIndexed { outputIndex, stream ->
            val simplifiedAudioStream = SimplifiedAudioStream(stream)
            val streamIndex = simplifiedAudioStream.index?.toIntOrNull() ?: error("Stream index not found")

            val inputSpecifier = if (streamIndexToFlacFileIndex.containsKey(streamIndex)) {
                val inputIndex = streamIndexToFlacFileIndex[streamIndex]!!
                "$inputIndex:a:0"
            } else {
                "0:$streamIndex"
            }
            ffmpegCommand.add("-map")
            ffmpegCommand.add(inputSpecifier)
        }

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add("copy")

        audioStreams.forEachIndexed { index, _ ->
            ffmpegCommand.add("-c:a:$index")
            ffmpegCommand.add("copy")
        }

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        audioStreams.forEachIndexed { index, _ ->
            ffmpegCommand.add("-map_metadata")
            ffmpegCommand.add("${index + 1}")
        }

        ffmpegCommand.add("-sn")

        ffmpegCommand.add(finalOutputFile.path)

        return ffmpegCommand.toTypedArray()
    }
}
