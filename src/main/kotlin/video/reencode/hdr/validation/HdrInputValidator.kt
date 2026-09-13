package video.reencode.hdr.validation

import data.command.CommandRunner
import kotlinx.serialization.json.*
import video.reencode.hdr.HdrOperation
import java.io.File
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Validates the media assumptions that are required to copy an HEVC stream safely.
 *
 * The validator deliberately does not infer Dolby Vision solely from container metadata. The
 * subsequent dovi_tool operation remains authoritative for the presence of an RPU.
 */
class HdrInputValidator(
    private val commandRunner: CommandRunner,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<ValidationKey, HdrInputInfo>()

    fun validate(file: File, operation: HdrOperation): HdrInputInfo {
        val key = ValidationKey(
            path = file.toPath().toAbsolutePath().normalize().toString(),
            size = file.length(),
            lastModified = file.lastModified(),
            operation = operation,
        )
        return cache[key] ?: validateUncached(file).also { cache[key] = it }
    }

    private fun validateUncached(file: File): HdrInputInfo {
        require(file.isFile && file.length() > 0L) {
            "O arquivo HDR não existe ou está vazio: ${file.name}"
        }

        val container = detectContainer(file)
        val output = runProbe(file)
        val root = try {
            json.parseToJsonElement(output).jsonObject
        } catch (exception: Exception) {
            throw IllegalArgumentException(
                "Não foi possível interpretar os metadados de ${file.name}: ${exception.message}",
                exception,
            )
        }

        validateContainerFormat(file, container, root)

        val streams = root["streams"]?.jsonArray ?: throw IllegalArgumentException("ffprobe não retornou fluxos para ${file.name}.")
        val videoStreams = streams.filter { stream ->
            stream.jsonObject["codec_type"]?.jsonPrimitive?.content == "video"
        }

        require(videoStreams.size == 1) {
            "${file.name}: a operação HDR exige exatamente uma faixa de vídeo principal HEVC; foram encontradas ${videoStreams.size}."
        }

        val video = videoStreams.single().jsonObject
        val codec = video.stringValue("codec_name")?.lowercase(Locale.ROOT)
        require(codec == "hevc") {
            "${file.name}: a faixa de vídeo precisa usar HEVC, mas foi detectado '${codec ?: "desconhecido"}'."
        }

        val frameRate = validateConstantFrameRate(file, video)
        val frameCount = extractFrameCount(video, root, parseRate(frameRate))
        validateDolbyVisionProfile(file, video)

        val streamIndex = video["index"]?.jsonPrimitive?.intOrNull ?: throw IllegalArgumentException("${file.name}: ffprobe não informou o índice da faixa de vídeo.")

        return HdrInputInfo(
            container = container,
            videoStreamIndex = streamIndex,
            codec = codec,
            frameRate = frameRate,
            frameCount = frameCount,
            profile = video.stringValue("profile"),
        )
    }

    private fun detectContainer(file: File): HdrContainer {
        return when (file.extension.lowercase(Locale.ROOT)) {
            "mkv" -> HdrContainer.MATROSKA
            "mp4" -> HdrContainer.MP4
            else -> throw IllegalArgumentException(
                "${file.name}: as operações HDR aceitam somente containers MKV e MP4."
            )
        }
    }

    private fun validateContainerFormat(file: File, container: HdrContainer, root: JsonObject) {
        val formatName = root["format"]?.jsonObject?.get("format_name")?.jsonPrimitive?.contentOrNull?.lowercase(Locale.ROOT)
            ?: throw IllegalArgumentException("${file.name}: ffprobe não informou o container real.")
        val valid = when (container) {
            HdrContainer.MATROSKA -> formatName.contains("matroska")
            HdrContainer.MP4 -> formatName.contains("mp4") || formatName.contains("mov")
        }
        require(valid) {
            "${file.name}: a extensão não corresponde ao container real '$formatName'."
        }
    }

    private fun runProbe(file: File): String {
        val command = arrayOf(
            "ffprobe",
            "-v", "error",
            "-show_streams",
            "-show_format",
            "-of", "json",
            file.absolutePath,
        )

        val (exitCode, output) = commandRunner.runCommand(command)
        if (exitCode != 0) {
            throw IllegalArgumentException("ffprobe falhou para ${file.name}: $output")
        }
        return output
    }

    private fun validateConstantFrameRate(file: File, video: JsonObject): String {
        val average = video.stringValue("avg_frame_rate")
        val real = video.stringValue("r_frame_rate")
        val averageRate = parseRate(average)
        val realRate = parseRate(real)
        val selectedRate = realRate ?: averageRate

        require(selectedRate != null) {
            "${file.name}: não foi possível determinar um frame rate válido."
        }

        if (averageRate != null && realRate != null) {
            val avgFps = averageRate.numerator.toDouble() / averageRate.denominator
            val realFps = realRate.numerator.toDouble() / realRate.denominator
            if (abs(avgFps - realFps) > 0.05 && abs(avgFps - realFps) / realFps > 0.01) {
                throw IllegalArgumentException(
                    "${file.name}: frame rate variável ou inconsistente não é suportado pela conversão HDR."
                )
            }
        }

        return "${selectedRate.numerator}/${selectedRate.denominator}"
    }

    private fun extractFrameCount(video: JsonObject, root: JsonObject, rationalFps: Rational?): Long? {
        video.stringValue("nb_frames")?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }
        video.stringValue("nb_read_frames")?.toLongOrNull()?.takeIf { it > 0L }?.let { return it }

        val tags = video["tags"]?.jsonObject
        if (tags != null) {
            for ((key, value) in tags) {
                if (key.startsWith("NUMBER_OF_FRAMES", ignoreCase = true)) {
                    val count = value.jsonPrimitive.contentOrNull?.toLongOrNull()
                    if (count != null && count > 0L) return count
                }
            }
        }

        val formatTags = root["format"]?.jsonObject?.get("tags")?.jsonObject
        if (formatTags != null) {
            for ((key, value) in formatTags) {
                if (key.startsWith("NUMBER_OF_FRAMES", ignoreCase = true)) {
                    val count = value.jsonPrimitive.contentOrNull?.toLongOrNull()
                    if (count != null && count > 0L) return count
                }
            }
        }

        val durationStr = video.stringValue("duration")
            ?: root["format"]?.jsonObject?.get("duration")?.jsonPrimitive?.contentOrNull
        val duration = durationStr?.toDoubleOrNull()
        if (duration != null && duration > 0.0 && rationalFps != null && rationalFps.denominator > 0L) {
            val fps = rationalFps.numerator.toDouble() / rationalFps.denominator
            if (fps > 0.0) {
                val estimated = (duration * fps).roundToLong()
                if (estimated > 0L) return estimated
            }
        }

        return null
    }

    private fun validateDolbyVisionProfile(file: File, video: JsonObject) {
        val explicitProfile = findString(video, setOf("dovi_profile", "dolby_vision_profile", "dv_profile")) ?: video.stringValue("profile")
        val normalized = explicitProfile?.lowercase(Locale.ROOT) ?: return
        if (!normalized.contains("dolby") && !normalized.contains("dovi") && !normalized.contains("dvhe") && !normalized.contains("dvh1")) {
            return
        }

        val profileNumber = Regex("""(?:dvhe|dvh1|dovi|profile)[^0-9]*(\d+)""").find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()

        if (profileNumber != null && profileNumber !in setOf(7, 8)) {
            throw IllegalArgumentException(
                "${file.name}: perfil Dolby Vision $profileNumber não é suportado; use P7 ou P8.1."
            )
        }
    }

    private fun findString(element: JsonElement, keys: Set<String>): String? {
        return when (element) {
            is JsonObject -> element.entries.firstNotNullOfOrNull { (key, value) ->
                if (key.lowercase(Locale.ROOT) in keys) {
                    value.jsonPrimitive.contentOrNull
                } else {
                    findString(value, keys)
                }
            }

            is JsonArray -> element.firstNotNullOfOrNull { findString(it, keys) }
            else -> null
        }
    }

    private fun JsonObject.stringValue(key: String): String? = this[key]?.jsonPrimitive?.contentOrNull

    private fun parseRate(value: String?): Rational? {
        if (value.isNullOrBlank() || value == "0/0") return null
        val parts = value.split("/")
        if (parts.size != 2) return null
        val numerator = parts[0].toLongOrNull() ?: return null
        val denominator = parts[1].toLongOrNull() ?: return null
        if (numerator <= 0L || denominator <= 0L) return null
        val divisor = gcd(abs(numerator), denominator)
        return Rational(numerator / divisor, denominator / divisor)
    }

    private fun gcd(first: Long, second: Long): Long {
        var a = first
        var b = second
        while (b != 0L) {
            val remainder = a % b
            a = b
            b = remainder
        }
        return a
    }

    private data class Rational(val numerator: Long, val denominator: Long)

    private data class ValidationKey(
        val path: String,
        val size: Long,
        val lastModified: Long,
        val operation: HdrOperation,
    )
}
