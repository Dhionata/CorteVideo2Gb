package ffprobe

import data.FileUtilities
import interfaces.CommandRunner
import interfaces.MkvToMp4
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfprobeMkvToMp4(
) : MkvToMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToMp4(inputFile: File, commandRunner: CommandRunner, streams: Streams): File {
        if (inputFile.extension == "mp4") {
            return inputFile.also { logger.info("the file extension is already ${inputFile.extension}") }
        }

        logger.info("${inputFile.extension.lowercase()} file detected, converting to MP4…")

        val finalOutputFile = prepareOutputFile(inputFile)
        val flacFiles = convertTrueHDToFLAC(inputFile, commandRunner, streams)

        val ffmpegCommand = buildFfmpegCommand(inputFile, flacFiles, streams, finalOutputFile)
        commandRunner.runCommand(ffmpegCommand, streams.getDuration(inputFile))

        flacFiles.forEach { it.delete() }

        return finalOutputFile
    }

    private fun prepareOutputFile(inputFile: File): File {
        val mp4File = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")
        return FileUtilities().generateUniqueFileName(mp4File).also {
            logger.info("Final output file: $it")
        }
    }

    private fun convertTrueHDToFLAC(inputFile: File, commandRunner: CommandRunner, streams: Streams): List<File> {
        val trueHDStreams = streams.getTrueHDStreams(inputFile)
        val flacFiles = mutableListOf<File>()

        trueHDStreams.forEachIndexed { index, (streamIndex, _) ->
            val flacFile = FileUtilities().generateUniqueFileName(
                File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_${index}.flac")
            )
            flacFiles.add(flacFile)
            commandRunner.runCommand(buildFlacCommand(inputFile, streamIndex, flacFile), streams.getDuration(inputFile))
        }

        return flacFiles
    }

    private fun buildFlacCommand(inputFile: File, streamIndex: Int, flacFile: File): Array<String> {
        return arrayOf(
            "ffmpeg", "-i", inputFile.absolutePath, "-map", "0:$streamIndex", "-c:a", "flac", flacFile.absolutePath
        ).also {
            logger.info("FFmpeg FLAC command: ${it.joinToString(" ")}")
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
            add("0:v") // Map video stream

            val trueHDStreams = streams.getTrueHDStreams(inputFile)
            val audioStreams = streams.getAudioStreams(inputFile)

            audioStreams.forEachIndexed { index, stream ->
                val trueHDIndex = trueHDStreams.indexOfFirst { it.second["index"] == stream["index"] }
                add("-map")
                if (trueHDIndex != -1) {
                    // Map corresponding FLAC and set metadata
                    add("${trueHDIndex + 1}:a")
                } else {
                    add("0:${stream["index"]}")
                }
                val language = stream["tags.language"] ?: "unk"
                val title = stream["tags.title"] ?: ""
                add("-metadata:s:a:$index")
                add("language=$language")
                add("-metadata:s:a:$index")
                add("title=$title")
            }

            add("-c:v")
            add("copy") // Copy video codec
            audioStreams.forEachIndexed { index, _ ->
                add("-c:a:$index")
                add("copy") // Copy audio codec for all audio streams
            }
            add("-sn") // Remove subtitles
            add(finalOutputFile.absolutePath)
        }
        logger.info("FFmpeg command: ${ffmpegCommand.joinToString(" ")}")
        return ffmpegCommand.toTypedArray()
    }
}
