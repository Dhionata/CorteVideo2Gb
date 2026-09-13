package video.reencode.hdr.detector

import data.streams.Streams
import org.slf4j.LoggerFactory
import video.reencode.hdr.HdrType
import java.io.File
import java.util.*

/** Detects HDR formats from normalized container and frame-level metadata. */
class DefaultHdrDetector(private val streamsImplementations: Set<Streams>) : HdrDetector {
    private val logger = LoggerFactory.getLogger(DefaultHdrDetector::class.java)

    override fun detectHdrType(file: File): HdrType {
        val videoStreamMaps = streamsImplementations.mapNotNull { implementation ->
            runCatching {
                implementation.getStreamsInfo(file).firstOrNull { stream ->
                    stream.isVideoStream()
                }
            }.onFailure {
                logger.warn("Could not read HDR metadata from ${implementation::class.simpleName}: ${it.message}")
            }.getOrNull()
        }

        if (videoStreamMaps.isEmpty()) {
            throw IllegalStateException(
                "Não foi possível obter a faixa de vídeo de ${file.name} para determinar o HDR."
            )
        }

        val hdrFormat = mergeVideoProperty(
            "hdr_format",
            videoStreamMaps,
            listOf("hdr_format", "HDR format", "HDR_Format", "HDR_Format_Compatibility"),
        )
        val colorSpace = mergeVideoProperty(
            "color_space",
            videoStreamMaps,
            listOf("color_space", "matrix_coefficients"),
        )
        val colorPrimaries = mergeVideoProperty(
            "color_primaries",
            videoStreamMaps,
            listOf("color_primaries", "colour_primaries"),
        )
        val colorTransfer = mergeVideoProperty(
            "color_transfer",
            videoStreamMaps,
            listOf("color_transfer", "transfer_characteristics"),
        )
        val masteringDisplay = mergeVideoProperty(
            "mastering_display",
            videoStreamMaps,
            listOf("MasteringDisplay_Luminance", "mastering_display_metadata"),
        )
        val maxCll = mergeVideoProperty(
            "max_cll",
            videoStreamMaps,
            listOf("MaxCLL", "max_content_light_level"),
        )

        // Format metadata has priority because it remains useful even when color tags were lost.
        if (hdrFormat?.contains("dolby vision") == true || hdrFormat?.contains("dovi") == true) {
            return HdrType.DOLBY_VISION
        }
        if (hdrFormat?.contains("hdr10+") == true || hdrFormat?.contains("smpte st 2094") == true) {
            return HdrType.HDR10_PLUS
        }
        if (colorTransfer == "arib-std-b67" || hdrFormat?.contains("hlg") == true) {
            return HdrType.HLG
        }

        val isPqBt2020 = colorTransfer == "smpte2084" && colorPrimaries == "bt2020"
        val hasStaticHdrMetadata = !masteringDisplay.isNullOrBlank() || !maxCll.isNullOrBlank()
        if (isPqBt2020 || hasStaticHdrMetadata) {
            if (colorSpace != null && colorSpace != "bt2020nc" && colorSpace != "unknown") {
                logger.warn(
                    "HDR metadata is inconsistent for ${file.name}: color space '$colorSpace', " +
                            "transfer '$colorTransfer', primaries '$colorPrimaries'."
                )
            }
            return HdrType.HDR10
        }

        val bitDepth = mergeVideoProperty(
            "bit_depth",
            videoStreamMaps,
            listOf("bits_per_raw_sample", "BitDepth", "pix_fmt"),
        )?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }

        if (bitDepth != null && bitDepth >= 10) {
            val frameSideData = streamsImplementations.flatMap { implementation ->
                runCatching { implementation.getFrameLevelHdrMetadata(file) }
                    .onFailure { logger.debug("Frame HDR probe failed: {}", it.message) }
                    .getOrDefault(emptyList())
            }.map { it.lowercase(Locale.ROOT) }

            if (frameSideData.any { it.contains("dolby vision") || it.contains("dovi") }) {
                return HdrType.DOLBY_VISION
            }
            if (frameSideData.any { it.contains("hdr10+") || it.contains("smpte st 2094") }) {
                return HdrType.HDR10_PLUS
            }
            if (frameSideData.any {
                    it.contains("mastering display metadata") ||
                            it.contains("content light level metadata")
                }) {
                return HdrType.HDR10
            }

            // A 10-bit stream without identifying metadata is not safe to call SDR.
            return HdrType.UNKNOWN
        }

        return HdrType.SDR
    }

    private fun mergeVideoProperty(
        propertyName: String,
        maps: List<Map<String, String>>,
        keys: List<String>,
    ): String? {
        val values = maps.mapNotNull { map ->
            keys.asSequence()
                .mapNotNull { key -> map.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value }
                .map { normalizeValue(it) }
                .firstOrNull { it.isNotBlank() && it != "unknown" && it != "n/a" }
        }
        val distinctValues = values.distinct()
        if (distinctValues.size > 1) {
            logger.warn(
                "Conflicting values for '$propertyName': ${distinctValues.joinToString()}. " +
                        "Using '${distinctValues.first()}'."
            )
        }
        return distinctValues.firstOrNull()
    }

    private fun normalizeValue(value: String): String {
        val normalized = value.trim().lowercase(Locale.ROOT)
        return when {
            normalized == "pq" || normalized.contains("smpte 2084") || normalized.contains("st 2084") -> "smpte2084"
            normalized == "bt.2020" || normalized == "bt2020" -> "bt2020"
            normalized.contains("bt.2020 non-constant") || normalized == "bt2020nc" -> "bt2020nc"
            normalized == "arib std-b67" || normalized == "arib-std-b67" -> "arib-std-b67"
            normalized == "limited" -> "tv"
            normalized == "full" -> "pc"
            else -> normalized
        }
    }

    private fun Map<String, String>.isVideoStream(): Boolean {
        return entries.any { (key, value) ->
            (key.equals("codec_type", ignoreCase = true) && value.equals("video", ignoreCase = true)) ||
                    (key == "@type" && value.equals("Video", ignoreCase = true))
        }
    }
}
