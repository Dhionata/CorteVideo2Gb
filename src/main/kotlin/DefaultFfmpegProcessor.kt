import interfaces.BitrateCalculator
import interfaces.FfmpegProcessor
import interfaces.SegmentTimeCalculator
import java.io.File
import java.util.logging.Level.INFO
import java.util.logging.Logger

class DefaultFfmpegProcessor : FfmpegProcessor {
    override fun processVideo(
        selectedFile: File,
        bitrateCalculator: BitrateCalculator,
        segmentTimeCalculator: SegmentTimeCalculator,
    ) {
        val fileName = selectedFile.nameWithoutExtension
        val parentDir = selectedFile.parentFile

        val inputFilePath = selectedFile.absolutePath
        val outputFilePath = if (selectedFile.extension == "mkv") {
            Logger.getGlobal().log(INFO, "Arquivo MKV detectado, convertendo para MP4...")
            val mp4File = File(parentDir, "$fileName.mp4")
            convertMkvToMp4(selectedFile, mp4File)
            mp4File.absolutePath
        } else {
            inputFilePath
        }

        val mp4File = File(parentDir, "$fileName.mp4")

        if (mp4File.length() < 2_000_000_000L) {
            return
        }

        val outputDir = File(parentDir, fileName)

        if (!outputDir.exists()) {
            outputDir.mkdir()
        }

        val outputFilePattern = outputDir.absolutePath + "/${fileName}_part%0d.mp4"

        val bitrate = bitrateCalculator.calculateBitrate(mp4File)
        val segmentTimeSeconds = segmentTimeCalculator.calculateSegmentTime(bitrate)
        val segmentTimeString = segmentTimeSeconds.toString()
        Logger.getGlobal().log(INFO, "Tempo de segmento calculado: $segmentTimeString segundos")

        val ffmpegCommand = arrayOf(
            "ffmpeg", "-i", outputFilePath,
            "-c", "copy",
            "-map", "0:v", // Mapear o vídeo
            "-map", "0:a", // Mapear todas as faixas de áudio
            "-f", "segment",
            "-segment_time", segmentTimeString,
            "-reset_timestamps", "1",
            outputFilePattern
        )

        try {
            val process = ProcessBuilder(*ffmpegCommand).redirectErrorStream(true).start()
            process.inputStream.bufferedReader()
                .use { it.lines().forEach { line -> Logger.getGlobal().log(INFO, line) } }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw RuntimeException("Processo do FFmpeg falhou com código de saída: $exitCode")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            throw e
        }
    }

    private fun convertMkvToMp4(inputFile: File, outputFile: File) {

        var finalOutputFile = outputFile
        var counter = 1

        while (finalOutputFile.exists()) {
            val name = outputFile.nameWithoutExtension + "_" + counter
            val parent = outputFile.parentFile
            finalOutputFile = File(parent, "$name.mp4")
            counter++
        }

        val ffmpegCommand = arrayOf(
            "ffmpeg", "-i", inputFile.absolutePath,
            "-c", "copy",
            "-sn", // Remover legendas embutidas
            finalOutputFile.absolutePath
        )

        try {
            val process = ProcessBuilder(*ffmpegCommand).redirectErrorStream(true).start()
            process.inputStream.bufferedReader()
                .use { it.lines().forEach { line -> Logger.getGlobal().log(INFO, line) } }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw RuntimeException("Conversão MKV para MP4 falhou com código de saída: $exitCode")
            }
        } catch (e: Exception) {
            e.printStackTrace()
            throw e
        }
    }
}
