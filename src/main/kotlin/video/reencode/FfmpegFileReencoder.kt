package video.reencode

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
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

    override fun reencodeFile(inputFile: File, desiredSizeInGB: Double?): File {
        val availableCodecs = codecs.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("Codec selecionado: $selectedCodec")

        val videoStreams = streams.getVideoStream(inputFile)
        if (videoStreams.isEmpty()) {
            throw IllegalArgumentException("Nenhum stream de vídeo encontrado no arquivo de entrada.")
        }

        val durationInSeconds = listOf<Streams>(FfprobeStreams(), MediainfoStreams()).firstNotNullOf { impl ->
            impl.getVideoDurationInSeconds(inputFile).takeIf { it != 0.0 }
        }
        if (durationInSeconds <= 0) {
            throw IllegalArgumentException("Não foi possível obter a duração do vídeo.")
        }
        logger.info("Duração do vídeo: $durationInSeconds segundos")

        val audioStreams = streams.getAudioStreams(inputFile)
        if (audioStreams.isEmpty()) {
            throw IllegalArgumentException("Nenhum stream de áudio encontrado no arquivo de entrada.")
        }

        // Verifica se há um tamanho desejado definido (maior que 0)
        val useBitrateCalculation = desiredSizeInGB is Number && desiredSizeInGB > 0.0
        var videoBitrate: Double? = null

        if (useBitrateCalculation) {
            // Calcula a soma dos bitrates dos streams de áudio
            var totalAudioBitrate = 0.0 // em bits por segundo
            for (audioStream in audioStreams) {
                val simplifiedAudioStream = SimplifiedAudioStream(audioStream)
                val bitrateStr = simplifiedAudioStream.bitrate
                // Se não conseguir converter, assume 320 kbps padrão
                val audioBitrate = bitrateStr?.toDoubleOrNull() ?: 320_000.0
                totalAudioBitrate += audioBitrate
            }
            logger.info("Bitrate total dos streams de áudio: $totalAudioBitrate bits por segundo")

            // Converte o tamanho desejado de GB para bits (1 GB = 8.589.934.592 bits)
            val desiredSizeInBits = desiredSizeInGB * 8_589_934_592.0
            val totalBitrate = desiredSizeInBits / durationInSeconds
            logger.info("Bitrate total calculado: $totalBitrate bits por segundo")

            videoBitrate = totalBitrate - totalAudioBitrate
            if (videoBitrate <= 0) {
                throw IllegalArgumentException("O tamanho desejado é muito pequeno para acomodar os streams de áudio.")
            }
            logger.info("Bitrate de vídeo calculado: $videoBitrate bits por segundo")
        } else {
            logger.info("Tamanho desejado não definido ou zero; utilizando modo de qualidade constante (-b:v 0).")
        }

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

        // Para o AV1 NVENC, usamos -cq:v 0 e -b:v 0 (modo qualidade constante)
        if (selectedCodec.lowercase() == "av1_nvenc") {
            ffmpegCommand.add("-cq:v")
            ffmpegCommand.add("0")
            // Se for modo de qualidade constante (ou seja, sem tamanho definido)
            ffmpegCommand.add("-b:v")
            if (!useBitrateCalculation) {
                ffmpegCommand.add("0")
            } else {
                ffmpegCommand.add(videoBitrate.toString())
            }
            ffmpegCommand.add("-preset")
            ffmpegCommand.add("slow")
        } else {
            // Para os demais codecs
            ffmpegCommand.add("-b:v")
            if (!useBitrateCalculation) {
                ffmpegCommand.add("0")
            } else {
                ffmpegCommand.add(videoBitrate.toString())
            }
            ffmpegCommand.add("-preset")
            ffmpegCommand.add("slow")
        }

        ffmpegCommand.add("-c:a")
        ffmpegCommand.add("copy")
        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")
        ffmpegCommand.add("-sn")
        ffmpegCommand.add(outputFile.absolutePath)

        commandRunner.runCommand(ffmpegCommand.toTypedArray(), durationInSeconds)
        return outputFile
    }
}
