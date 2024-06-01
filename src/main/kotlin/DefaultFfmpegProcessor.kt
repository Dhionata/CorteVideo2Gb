import interfaces.BitrateCalculator
import interfaces.FfmpegProcessor
import interfaces.SegmentTimeCalculator
import java.io.File
import java.util.logging.Logger

class DefaultFfmpegProcessor : FfmpegProcessor {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator,
        segmentTimeCalculator: SegmentTimeCalculator,
    ) {
        val fileName = selectedFile.nameWithoutExtension
        val parentDir = selectedFile.parentFile

        val outputFilePath = handleMkvConversion(selectedFile, parentDir, fileName)

        val mp4File = File(parentDir, "$fileName.mp4")
        if (mp4File.length() < 2_000_000_000L) {
            return
        }

        val outputDir = File(parentDir, fileName)
        if (!outputDir.exists()) {
            outputDir.mkdir()
        }

        val bitrate = bitrateCalculator.calculateBitrate(mp4File)
        var segmentTimeSeconds = segmentTimeCalculator.calculateSegmentTime(bitrate)

        while (true) {
            val outputFilePattern = "${outputDir.absolutePath}/${fileName}_part%0d.mp4"

            val ffmpegCommand = arrayOf(
                "ffmpeg", "-i", outputFilePath,
                "-c", "copy",
                "-map", "0",
                "-f", "segment",
                "-segment_time", segmentTimeSeconds.toString(),
                "-reset_timestamps", "1",
                outputFilePattern
            )

            runFfmpegCommand(ffmpegCommand)

            if (areAllSegmentsBelowLimit(outputDir)) {
                break
            } else {
                segmentTimeSeconds *= 0.9 // Diminui o tempo do segmento em 10%
                clearOutputDir(outputDir)
                logger.info("Diminuído segmentTimeSeconds para $segmentTimeSeconds")
            }
        }
    }

    private fun handleMkvConversion(selectedFile: File, parentDir: File, fileName: String): String {
        return if (selectedFile.extension == "mkv") {
            logger.info("Arquivo MKV detectado, convertendo para MP4...")
            val mp4File = File(parentDir, "$fileName.mp4")
            convertMkvToMp4(selectedFile, mp4File)
            mp4File.absolutePath
        } else {
            selectedFile.absolutePath
        }
    }

    private fun convertMkvToMp4(inputFile: File, outputFile: File) {
        val finalOutputFile = generateUniqueFileName(outputFile)
        val ffmpegCommand = arrayOf(
            "ffmpeg", "-i", inputFile.absolutePath,
            "-c", "copy",
            "-sn",
            "-map", "0",
            finalOutputFile.absolutePath
        )
        runFfmpegCommand(ffmpegCommand)
    }

    private fun generateUniqueFileName(file: File): File {
        var finalOutputFile = file
        var counter = 1

        while (finalOutputFile.exists()) {
            val name = "${file.nameWithoutExtension}_$counter"
            finalOutputFile = File(file.parentFile, "$name.mp4")
            counter++
        }

        return finalOutputFile.also { logger.info("Generated unique file $finalOutputFile") }
    }

    private fun runFfmpegCommand(command: Array<String>) {
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        process.inputStream.bufferedReader().use { reader ->
            reader.lines().forEach { line -> logger.info(line) }
        }
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            throw RuntimeException("Processo do FFmpeg falhou com código de saída: $exitCode")
        }
    }

    private fun areAllSegmentsBelowLimit(outputDir: File, sizeLimit: Long = 2_000_000_000L): Boolean {
        val segmentFiles = outputDir.listFiles()?.filter { it.isFile } ?: emptyList()
        return segmentFiles.all { it.length() < sizeLimit }
    }

    private fun clearOutputDir(outputDir: File) {
        outputDir.listFiles()?.forEach { it.delete() }
    }
}
