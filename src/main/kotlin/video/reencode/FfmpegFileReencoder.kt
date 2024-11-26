package video.reencode

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.Streams
import data.streams.audio.SimplifiedAudioStream
import ui.JOptionPaneUserNotifier
import ui.UserNotifier
import video.codecs.Codecs
import video.codecs.FfmpegCodecs
import java.io.File
import java.util.logging.Logger

class FfmpegFileReencoder(
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val streams: Streams = FfprobeStreams(),
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : FileReencoder {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun reencodeFile(inputFile: File, desiredSizeInGB: Double): File {
        val availableCodecs = codecs.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("Codec selecionado: $selectedCodec")

        val videoStreams = streams.getVideoStream(inputFile)

        if (videoStreams.isEmpty()) {
            throw IllegalArgumentException("Nenhum stream de vídeo encontrado no arquivo de entrada.")
        }

        val durationInSeconds = streams.getVideoDurationInSeconds(inputFile)

        if (durationInSeconds <= 0) {
            throw IllegalArgumentException("Não foi possível obter extension duração do vídeo.")
        }
        logger.info("Duração do vídeo: $durationInSeconds segundos")

        // Converter o tamanho desejado de GB para bits (1 GB = 8,589,934,592 bits)
        val desiredSizeInBits = desiredSizeInGB * 8_589_934_592.0
        val totalBitrate = desiredSizeInBits / durationInSeconds  // bits por segundo
        logger.info("Bitrate total calculado: $totalBitrate bits por segundo")

        val audioStreams = streams.getAudioStreams(inputFile)
        var totalAudioBitrate = 0.0 // bits por segundo

        for (audioStream in audioStreams) {
            val simplifiedAudioStream = SimplifiedAudioStream(audioStream)
            val bitrateStr = simplifiedAudioStream.bitrate

            val audioBitrate = if (bitrateStr != null) {
                bitrateStr.toDoubleOrNull() ?: 320_000.0 // Se não for possível parsear, usar valor padrão
            } else {
                // Se bit_rate não estiver disponível, assumir um valor padrão (e.g., 128 kbps)
                320_000.0
            }
            totalAudioBitrate += audioBitrate
        }
        logger.info("Bitrate total dos streams de áudio: $totalAudioBitrate bits por segundo")

        val videoBitrate = totalBitrate - totalAudioBitrate

        if (videoBitrate <= 0) {
            throw IllegalArgumentException("O tamanho desejado é muito pequeno para acomodar os streams de áudio.")
        }
        logger.info("Bitrate de vídeo calculado: $videoBitrate bits por segundo")

        val maxVideoBitrate = streams.getVideoBitRate(inputFile).toDouble()
        logger.info("Bitrate de vídeo original: $maxVideoBitrate bits por segundo")

        val outputFile = fileUtilities.generateUniqueFileName(
            File(inputFile.parentFile, "${inputFile.nameWithoutExtension}_reencoded.${inputFile.extension}")
        )
        logger.info("Arquivo de saída: ${outputFile.absolutePath}")

        val ffmpegCommand = mutableListOf<String>()
        ffmpegCommand.add("ffmpeg")
        ffmpegCommand.add("-i")
        ffmpegCommand.add(inputFile.absolutePath)

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v")

        audioStreams.forEach { stream ->
            val index = stream["index"] ?: error("Índice do stream de áudio não encontrado")
            ffmpegCommand.add("-map")
            ffmpegCommand.add("0:$index")
        }

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add(selectedCodec)
        ffmpegCommand.add("-b:v")
        ffmpegCommand.add(videoBitrate.toInt().toString())

        ffmpegCommand.add("-preset")
        ffmpegCommand.add("slow")

        ffmpegCommand.add("-c:extension")
        ffmpegCommand.add("copy")

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")

        ffmpegCommand.add("-sn")

        ffmpegCommand.add(outputFile.absolutePath)

        commandRunner.runCommand(ffmpegCommand.toTypedArray(), durationInSeconds)

        return outputFile
    }
}
