package ffprobe

import data.FileUtilitiesDefault
import interfaces.AudioStreamToFlac
import interfaces.CommandRunner
import interfaces.FileUtilities
import interfaces.MkvToMp4
import interfaces.Streams
import interfaces.VideoCodec
import java.io.File
import java.util.logging.Logger

class FfprobeMkvToMp4() : MkvToMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    private val unsupportedVideoCodecInMp4 = listOf<String>(
        "wmv3", "vc1"
    )

    override fun convertToMp4(
        inputFile: File,
        commandRunner: CommandRunner,
        streams: Streams,
        audioStreamToFlac: AudioStreamToFlac,
        videoCodec: VideoCodec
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
            videoCodec.buildAndRunCommand(inputFile, flacFiles)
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
        inputFile: File, flacFiles: List<File>, streams: Streams, finalOutputFile: File
    ): Array<String> {
        val ffmpegCommand = mutableListOf("ffmpeg", "-i", inputFile.absolutePath).apply {
            flacFiles.forEach { file ->
                add("-i")
                add(file.absolutePath)
            }
            add("-map")
            add("0:v")

            val unsupportedStreams = streams.getUnsupportedAudioStreams(inputFile)
            val audioStreams = streams.getAudioStreams(inputFile)

            audioStreams.forEachIndexed { index, stream ->
                val unsupportedIndex = unsupportedStreams.indexOfFirst { it.second["index"] == stream["index"] }
                add("-map")
                if (unsupportedIndex != -1) {
                    add("${unsupportedIndex + 1}:a")
                } else {
                    add("0:${stream["index"]}")
                }
                val language = stream["tags.language"] ?: ""
                val title = stream["tags.title"] ?: ""
                add("-metadata:s:a:$index")
                add("language=$language")
                add("-metadata:s:a:$index")
                add("title=$title")
            }

            add("-c:v")
            add("copy")
            audioStreams.forEachIndexed { index, _ ->
                add("-c:a:$index")
                add("copy")
            }
            add("-sn")
            add(finalOutputFile.absolutePath)
        }
        logger.info("FFmpeg command: ${ffmpegCommand.joinToString(" ")}")
        return ffmpegCommand.toTypedArray()
    }
}
