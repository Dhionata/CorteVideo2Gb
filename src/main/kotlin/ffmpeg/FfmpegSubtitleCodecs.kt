package ffmpeg

import interfaces.SubtitleCodecs
import org.mozilla.universalchardet.UniversalDetector
import java.io.File
import java.nio.charset.Charset
import java.util.UUID
import java.util.logging.Logger

class FfmpegSubtitleCodecs(override val universalDetector: UniversalDetector = UniversalDetector(null)) : SubtitleCodecs {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun getSupportedSubtitleCodecs(): List<String> {
        val command = arrayOf("ffmpeg", "-codecs")
        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText().trim()

        return output.substringAfter("-------").lines()
            .filter { it.length > 1 && it[3] == 'S' }
            .map { it.substring(7).trim().substringBefore(" ") }.also { logger.info(it.toList().toString()) }
    }

    override fun convertSubtitleIfNeeded(subtitleFile: File, targetCodec: String, charEncoding: String) {
        val tempOutputFile = File(subtitleFile.parentFile, "converted_subtitle${UUID.randomUUID()}.srt").also {
            it.deleteOnExit()
        }

        val command = arrayOf(
            "ffmpeg",
            "-sub_charenc",
            charEncoding,
            "-i",
            subtitleFile.absolutePath,
            "-c:s",
            targetCodec,
            tempOutputFile.absolutePath
        ).also { logger.info(it.joinToString(" ")) }

        val process = ProcessBuilder(*command).redirectErrorStream(true).start()
        val result = process.inputStream.bufferedReader().readText().trim()

        if (result.isNotEmpty() && !result.contains("Error")) {
            tempOutputFile.copyTo(subtitleFile, true)
            logger.info("Converted to $targetCodec")
        } else {
            throw IllegalStateException("Failed to convert subtitle file:\n$result")
        }
    }

    override fun charset(file: File): Charset? {
        val buffer = file.readBytes()
        val detector = UniversalDetector(null)
        detector.handleData(buffer, 0, buffer.size)
        detector.dataEnd()

        val charsetName = detector.detectedCharset
        detector.reset()

        return if (charsetName != null) Charset.forName(charsetName) else null
    }

}
