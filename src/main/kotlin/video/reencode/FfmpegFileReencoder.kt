package video.reencode

import data.command.CommandRunner
import data.command.CommandRunnerDefault
import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import data.streams.FfprobeStreams
import data.streams.MediainfoStreams
import data.streams.Streams
import data.streams.audio.AudioStream
import ui.userNotifier.JOptionPaneUserNotifier
import ui.userNotifier.UserNotifier
import video.codecs.Codecs
import video.codecs.FfmpegCodecs
import java.io.File
import java.util.logging.Logger

class FfmpegFileReencoder(
    private val codecs: Codecs = FfmpegCodecs(),
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(),
    private val streamsList: List<Streams> = listOf<Streams>(FfprobeStreams(), MediainfoStreams()),
    private val commandRunner: CommandRunner = CommandRunnerDefault(),
    private val fileUtilities: FileUtilities = FileUtilitiesDefault(),
) : FileReencoder {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun reencodeFile(inputFile: File, desiredSizeInGB: Double?): File {
        val availableCodecs = codecs.getAvailableCodecs()
        val selectedCodec = userNotifier.codecSelection(availableCodecs)
        logger.info("Codec selecionado: $selectedCodec")

        val videoStreams = streamsList.firstNotNullOf { it.getVideoStream(inputFile) }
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

        val audioStreams = streamsList.firstNotNullOf { it.getAudioStreams(inputFile) }

        if (audioStreams.isEmpty()) {
            throw IllegalArgumentException("Nenhum stream de áudio encontrado no arquivo de entrada.")
        }

        val useBitrateCalculation = desiredSizeInGB is Number && desiredSizeInGB > 0.0
        var videoBitrate: Double? = null

        if (useBitrateCalculation) {
            var totalAudioBitrate = 0.0 // em bits por segundo

            audioStreams.forEach { audioStream ->
                val audioBitrate = audioStream.bitrate?.toDoubleOrNull() ?: 320_000.0
                totalAudioBitrate += audioBitrate
            }
            logger.info("Bitrate total dos streams de áudio: $totalAudioBitrate bits por segundo")

            val desiredSizeInBits = desiredSizeInGB * 8_589_934_592.0
            val totalBitrate = desiredSizeInBits / durationInSeconds
            logger.info("Bitrate total calculado: $totalBitrate bits por segundo")

            videoBitrate = totalBitrate - totalAudioBitrate

            if (videoBitrate <= 0) {
                throw IllegalArgumentException("O tamanho desejado é muito pequeno para acomodar os streams de áudio.")
            }
            logger.info("Bitrate de vídeo calculado: $videoBitrate bits por segundo")
        } else {
            logger.info("Tamanho desejado não definido ou zero; utilizando modo de qualidade constante (-cq:v 0).")
        }
        val extension = userNotifier.whichExtension(inputFile.extension)

        val outputFile = fileUtilities.generateUniqueFileName(
            File(
                inputFile.parentFile, "${inputFile.nameWithoutExtension}_reencoded.${inputFile.extension}${if (extension != "") "." else ""}$extension"
            )
        )

        val ffmpegCommand = buildFfmpegCommand(inputFile, audioStreams, selectedCodec, useBitrateCalculation, videoBitrate, outputFile)

        commandRunner.runCommand(ffmpegCommand.toTypedArray())
        return outputFile
    }

    private fun buildFfmpegCommand(
        inputFile: File,
        audioStreams: List<AudioStream>,
        selectedCodec: String,
        useBitrateCalculation: Boolean,
        videoBitrate: Double?,
        outputFile: File,
    ): MutableList<String> {
        logger.info("Arquivo de saída: ${outputFile.path}")

        val ffmpegCommand = mutableListOf<String>()
        ffmpegCommand.add("ffmpeg")
        ffmpegCommand.add("-i")
        ffmpegCommand.add(inputFile.path)

        ffmpegCommand.add("-map")
        ffmpegCommand.add("0:v")

        audioStreams.forEach { audioStream ->
            val index = audioStream.index ?: error("Índice do stream de áudio não encontrado")
            ffmpegCommand.add("-map")
            ffmpegCommand.add("0:$index")
        }

        ffmpegCommand.add("-c:v")
        ffmpegCommand.add(selectedCodec)

        if (useBitrateCalculation) {
            ffmpegCommand.add("-b:v")
            ffmpegCommand.add(videoBitrate.toString())
        } else {
            ffmpegCommand.add("-cq:v")
            ffmpegCommand.add("0")
        }

        val codecPresetMap = mapOf(
            "libsvtav1" to "0",
            "av1_nvenc" to "p7",
        )

        val preset = codecPresetMap[selectedCodec] ?: "slower"

        ffmpegCommand.add("-preset")
        ffmpegCommand.add(preset)

        val inputExtension = inputFile.extension.lowercase()
        val outputExtension = outputFile.extension.lowercase()

        audioStreams.forEachIndexed { i, audioStream ->
            val audioCodec = if (audioStream.codec?.equals("pcm_bluray", ignoreCase = true) == true && (outputExtension != inputExtension)) {
                "flac"
            } else {
                "copy"
            }
            ffmpegCommand.add("-c:a:$i")
            ffmpegCommand.add(audioCodec)

            if (audioCodec == "flac") {
                ffmpegCommand.add("-compression_level")
                ffmpegCommand.add("8")
            }
        }

        ffmpegCommand.add("-map_metadata")
        ffmpegCommand.add("0")
        ffmpegCommand.add("-sn")
        ffmpegCommand.add(outputFile.path)

        return ffmpegCommand
    }
}
