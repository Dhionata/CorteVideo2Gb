package mp4

import audio.flac.AudioStreamToFlac
import data.command.CommandRunner
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.SimplifiedAudioStream
import data.streams.Streams
import video.codecs.VideoCodec
import java.io.File
import java.util.logging.Logger

class FfprobeMkvToMp4 : MkvToMp4 {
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

        logger.info("${inputFile.extension.lowercase()} file detected, converting to MP4…")

        val finalOutputFile = prepareOutputFile(inputFile)
        val flacFiles = audioStreamToFlac.convertToFLAC(inputFile, commandRunner, streams)

        val finalFile = if (streams.getVideoStream(inputFile).any {
                it.value in unsupportedVideoCodecInMp4
            }) {
            logger.warning("Unsupported Video Codec for ${inputFile.name}")
            videoCodec.reencode(inputFile, flacFiles)
        } else {
            inputFile
        }

        val ffmpegCommand = buildFfmpegCommand(finalFile, flacFiles, streams, finalOutputFile)
        commandRunner.runCommand(ffmpegCommand, streams.getDuration(finalFile))

        flacFiles.forEach { it.deleteOnExit() }

        return finalOutputFile
    }

    private fun prepareOutputFile(inputFile: File, fileUtilities: FileUtilities = FileUtilitiesDefault()): File {
        val mp4File = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")
        return fileUtilities.generateUniqueFileName(mp4File).also {
            logger.info("Final output file .mp4: $it")
        }
    }

    private fun buildFfmpegCommand(
        inputFile: File, flacFiles: List<File>, streams: Streams, finalOutputFile: File,
    ): Array<String> {
        val ffmpegCommand = mutableListOf<String>("ffmpeg", "-i", inputFile.absolutePath)

        flacFiles.forEach { file ->
            ffmpegCommand.add("-i")
            ffmpegCommand.add(file.absolutePath)
        }

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v")

        val unsupportedStreams = streams.getUnsupportedAudioStreams(inputFile)
        val audioStreams = streams.getAudioStreams(inputFile)

        audioStreams.forEachIndexed { index, stream ->
            val unsupportedIndex = unsupportedStreams.indexOfFirst { it.second["index"] == stream["index"] || it.second["@typeorder"] == stream["@typeorder"] }

            ffmpegCommand.add("-map")

            if (unsupportedIndex != -1) {
                ffmpegCommand.add("${unsupportedIndex + 1}:permissions")
            } else {
                ffmpegCommand.add("0:${stream["index"] ?: stream["@typeorder"]}")
            }

            val simplifiedAudioStream = SimplifiedAudioStream(stream)

            ffmpegCommand.add("-metadata:s:a:$index")
            ffmpegCommand.add("language=${simplifiedAudioStream.language}")
            ffmpegCommand.add("-metadata:s:a:$index")
            ffmpegCommand.add("title=${simplifiedAudioStream.title}")
        }

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add("copy")

        audioStreams.forEachIndexed { index, _ ->
            ffmpegCommand.add("-c:a:$index")
            ffmpegCommand.add("copy")
        }

        ffmpegCommand.add("-sn")

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        ffmpegCommand.add(finalOutputFile.absolutePath)

        logger.info("buildFfmpegCommand ffmpeg command: ${ffmpegCommand.joinToString(" ")}")

        return ffmpegCommand.toTypedArray()
    }
}
