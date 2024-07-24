package ffprobe

import data.FileUtilities
import interfaces.CommandRunner
import interfaces.MkvToMp4
import interfaces.Streams
import java.io.File
import java.util.logging.Logger

class FfprobeMkvToMp4 : MkvToMp4 {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun convertToMp4(
        inputFile: File, commandRunner: CommandRunner, streams: Streams
    ): String {
        if (inputFile.extension.equals("mp4", true)) {
            return inputFile.absolutePath
        }

        logger.info("${inputFile.extension.lowercase()} file detected, converting to MP4…")

        val mp4File = File(inputFile.parentFile, "${inputFile.nameWithoutExtension}.mp4")
        val finalOutputFile = FileUtilities().generateUniqueFileName(mp4File)
        logger.info("Final output file: $finalOutputFile")

        val trueHDStreams = streams.getTrueHDStreams(inputFile)
        val flacFiles = mutableListOf<File>()

        // Convert TrueHD streams to FLAC
        trueHDStreams.forEachIndexed { index, (streamIndex, _) ->
            val flacFile = FileUtilities().generateUniqueFileName(
                File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_${index}.flac")
            )
            flacFiles.add(flacFile)

            val ffmpegFlacCommand = arrayOf(
                "ffmpeg", "-i", inputFile.absolutePath, "-map", "0:$streamIndex", "-c:a", "flac", flacFile.absolutePath
            )
            logger.info("FFmpeg FLAC command: ${ffmpegFlacCommand.joinToString(" ")}")
            commandRunner.runCommand(ffmpegFlacCommand, streams.getDuration(inputFile))
        }

        // Build the FFmpeg command to convert MKV to MP4 and include FLAC audio
        val ffmpegCommand = mutableListOf(
            "ffmpeg", "-i", inputFile.absolutePath
        ).apply {
            flacFiles.forEach { file ->
                add("-i")
                add(file.absolutePath)
            }
            add("-map")
            add("0:v") // Map video stream

            // Map audio streams, replacing TrueHD with FLAC
            val audioStreams = streams.getStreamsInfo(inputFile).filter { it["codec_type"] == "audio" }
            audioStreams.forEachIndexed { index, stream ->
                val trueHDIndex = trueHDStreams.indexOfFirst { it.second["index"] == stream["index"] }
                if (trueHDIndex != -1) {
                    add("-map")
                    add("${trueHDIndex + 1}:a") // Map corresponding FLAC
                    add("-metadata:s:a:$index")
                    add("language=${trueHDStreams[trueHDIndex].second["language"] ?: "unk"}") // Definir idioma
                    add("-metadata:s:a:$index")
                    add("title=${stream["title"] ?: ""}") // Definir título
                } else {
                    add("-map")
                    add("0:${stream["index"]}") // Map original audio stream
                    add("-metadata:s:a:$index")
                    add("language=${stream["language"] ?: "unk"}") // Definir idioma
                    add("-metadata:s:a:$index")
                    add("title=${stream["title"] ?: ""}") // Definir título
                }
            }

            add("-c:v")
            add("copy") // Copy video codec
            audioStreams.forEachIndexed { index, _ ->
                add("-c:a:$index")
                add("copy") // Copy audio codec for all audio streams
            }
            add("-sn") // Remove subtitles
        } + arrayOf(
            finalOutputFile.absolutePath
        )

        logger.info("FFmpeg command: ${ffmpegCommand.joinToString(" ")}")
        commandRunner.runCommand(ffmpegCommand.toTypedArray(), streams.getDuration(inputFile))

        // Clean up FLAC files after conversion
        flacFiles.forEach { it.delete() }

        return finalOutputFile.absolutePath
    }
}
