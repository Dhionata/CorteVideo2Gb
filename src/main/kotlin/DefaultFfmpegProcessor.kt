import interfaces.FfmpegProcessor
import java.io.File
import java.util.logging.Level.INFO
import java.util.logging.Logger
import javax.swing.JOptionPane

// Implementation of FFmpeg processor
class DefaultFfmpegProcessor : FfmpegProcessor {
    override fun processVideo(selectedFile: File, segmentTimeSeconds: Long) {
        val segmentTimeString = segmentTimeSeconds.toString()
        Logger.getGlobal().log(INFO, "Tempo de segmento calculado: $segmentTimeString segundos")

        val fileName = selectedFile.nameWithoutExtension
        val parentDir = selectedFile.parentFile
        val outputDir = File(parentDir, fileName)

        if (!outputDir.exists()) {
            outputDir.mkdir()
        }

        val outputFilePattern = outputDir.absolutePath + "/${fileName}_part%0d.mp4"
        val ffmpegCommand = arrayOf(
            "ffmpeg",
            "-i",
            selectedFile.absolutePath,
            "-map",
            "0",
            "-map",
            "-0:s",  // Excluir legendas (stream de legendas)
            "-c",
            "copy",
            "-segment_time",
            segmentTimeString,
            "-f",
            "segment",
            "-reset_timestamps",
            "1",
            outputFilePattern
        )

        try {
            val process = ProcessBuilder(*ffmpegCommand).redirectErrorStream(true).start()
            process.inputStream.bufferedReader()
                .use { it.lines().forEach { line -> Logger.getGlobal().log(INFO, line) } }
            process.waitFor()
            JOptionPane.showMessageDialog(
                null, "Processo concluído com sucesso!", "Sucesso", JOptionPane.INFORMATION_MESSAGE
            )
        } catch (e: Exception) {
            e.printStackTrace()
            JOptionPane.showMessageDialog(
                null, "Ocorreu um erro durante o processamento.", "Erro", JOptionPane.ERROR_MESSAGE
            )
        }
    }
}
