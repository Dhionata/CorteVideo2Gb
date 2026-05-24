package video.reencode.hdr.detector

import data.streams.Streams
import java.io.File
import org.slf4j.LoggerFactory
import video.reencode.hdr.HdrType

/**
 * Default implementation of the [HdrDetector] interface.
 *
 * This class attempts to detect the HDR format of a video file by analyzing its metadata
 * through various stream implementations. It looks for color space (e.g., BT.2020), transfer
 * characteristics (e.g., SMPTE 2084 / PQ), and specific HDR metadata tags like MaxCLL,
 * MasteringDisplay_Luminance, or Dolby Vision configuration boxes.
 *
 * If container-level metadata is missing (common in some 10-bit MKV files), it can fall back
 * to frame-level side data analysis.
 *
 * @property streamsImplementations A set of [Streams] utilities used to extract metadata from the file.
 */
class DefaultHdrDetector(private val streamsImplementations: Set<Streams>) : HdrDetector {
    companion object {
        private val logger = LoggerFactory.getLogger(DefaultHdrDetector::class.java)
    }

    /**
     * Orchestrates the HDR detection process.
     *
     * Merges properties from different stream parsers and applies heuristics to classify the video.
     *
     * @param file The video file to analyze.
     * @return The specific [video.reencode.hdr.HdrType] detected, falling back to [video.reencode.hdr.HdrType.SDR] if no HDR indicators are found.
     * @throws IllegalStateException If video stream information cannot be extracted.
     */
    override fun detectHdrType(file: File): HdrType {
        val videoStreamMaps = streamsImplementations.mapNotNull {
            it.getStreamsInfo(file).firstOrNull { stream ->
                stream["codec_type"] == "video" || stream["@type"] == "Video"
            }
        }

        if (videoStreamMaps.isEmpty()) {
            logger.warn("Could not retrieve video stream info from any provider for file ${file.name}. Probably empty or not a video file.")
            throw IllegalStateException("Could not retrieve video stream info from any provider for file ${file.name}. Cannot determine HDR type.")
        }

        val colorSpace = mergeVideoProperty("color_space", videoStreamMaps, listOf("color_space", "matrix_coefficients"))?.lowercase()
        val colorPrimaries = mergeVideoProperty("color_primaries", videoStreamMaps, listOf("color_primaries", "colour_primaries"))?.lowercase()
        val colorTransfer = mergeVideoProperty("color_transfer", videoStreamMaps, listOf("color_transfer", "transfer_characteristics"))?.lowercase()
        val masteringDisplayMetadata = mergeVideoProperty("mastering_display_present_check", videoStreamMaps, listOf("MasteringDisplay_Luminance"))
        val maxCLL = mergeVideoProperty("max_cll_present_check", videoStreamMaps, listOf("MaxCLL"))
        val hdrFormatString = mergeVideoProperty("hdr_format", videoStreamMaps, listOf("hdr_format", "HDR format", "HDR_Format", "HDR_Format_Compatibility"))

        val isLikelyHDRBasedOnTransferPrimaries = (colorTransfer == "smpte2084" || colorTransfer == "arib-std-b67") && (colorPrimaries == "bt2020")

        if (isLikelyHDRBasedOnTransferPrimaries) {
            if (colorSpace != "bt2020nc" && colorSpace != null && colorSpace != "unknown") {
                logger.warn(
                    "Potential metadata inconsistency: Merged Transfer/Primaries suggest HDR ($colorTransfer/$colorPrimaries), but merged Color Space is '$colorSpace' (expected 'bt2020nc' for common HDR). Proceeding based on Transfer/Primaries."
                )
            } else if (colorSpace == null || colorSpace == "unknown") {
                logger.debug("Merged Transfer/Primaries suggest HDR, but merged Color Space tag is missing or unknown. Relying on Transfer/Primaries.")
            }
        } else {
            if (colorSpace == "bt2020nc") {
                logger.warn(
                    "Potential metadata inconsistency: Merged Transfer/Primaries suggest SDR or are missing/invalid ($colorTransfer/$colorPrimaries), but merged Color Space is 'bt2020nc' (typical for HDR). Proceeding based on Transfer/Primaries (likely SDR)."
                )
            }
        }

        // Se os metadados de container não indicam HDR, tentamos uma análise mais profunda (frame-level)
        // Isso é útil para arquivos 10-bit onde os metadados globais foram perdidos.
        if (!isLikelyHDRBasedOnTransferPrimaries) {
            // Verifica se é 10-bit (ou superior)
            val bitDepth = mergeVideoProperty("bit_depth", videoStreamMaps, listOf("bits_per_raw_sample", "BitDepth"))?.toIntOrNull()

            if (bitDepth != null && bitDepth >= 10) {
                logger.info("File is 10-bit ($bitDepth) but lacks container HDR metadata. Checking frame-level side data.")

                // Tenta encontrar metadados nos frames usando as implementações de Streams
                for (streamsImpl in streamsImplementations) {
                    val frameSideData = streamsImpl.getFrameLevelHdrMetadata(file)
                    if (frameSideData.isNotEmpty()) {
                        logger.info("Found frame-level HDR side data: $frameSideData")

                        if (frameSideData.any { it.contains("Dolby Vision", true) }) return HdrType.DOLBY_VISION
                        if (frameSideData.any { it.contains("HDR10+", true) }) return HdrType.HDR10_PLUS
                        if (frameSideData.any { it.contains("Mastering Display Metadata", true) || it.contains("Content Light Level Metadata", true) }) return HdrType.HDR10

                        // Se encontrou algo mas não específico, assume HDR10 se for 10-bit
                        return HdrType.HDR10
                    }
                }
            }

            return HdrType.SDR
        }

        if (hdrFormatString?.contains("Dolby Vision", true) == true) {
            logger.debug("Dolby Vision detected based on merged format string: $hdrFormatString")
            return HdrType.DOLBY_VISION
        }

        if (hdrFormatString != null && hdrFormatString.contains("HDR10+", true) || hdrFormatString?.contains("SMPTE ST 2094 App 4", true) == true) {
            logger.debug("HDR10+ detected based on merged format string or side data.")
            return HdrType.HDR10_PLUS
        }

        if (colorTransfer == "arib-std-b67") {
            logger.debug("HLG detected based on merged color_transfer 'arib-std-b67'.")
            return HdrType.HLG
        }

        if (!masteringDisplayMetadata.isNullOrBlank() || !maxCLL.isNullOrBlank()) {
            logger.debug("HDR10 (static metadata) detected based on merged mastering display or maxCLL presence.")
            return HdrType.HDR10
        }

        logger.debug("Basic HDR (BT.2020/PQ) detected without clear static/dynamic metadata or specific HLG transfer from merged data. Assuming HDR10 base.")
        return HdrType.HDR10
    }

    private fun mergeVideoProperty(
        propertyName: String,
        maps: List<Map<String, String>>,
        keys: List<String>,
    ): String? {
        var firstFoundValue: String? = null
        val allFoundValues = mutableSetOf<String>()

        for (map in maps) {
            for (key in keys) {
                val candidate = map[key]

                if (candidate != null && candidate.isNotBlank() && candidate.lowercase() != "unknown") {
                    val normalizedCandidate = normalizeValue(candidate)
                    allFoundValues.add(normalizedCandidate)
                    if (firstFoundValue == null) {
                        firstFoundValue = candidate
                    }
                    break
                }
            }
        }

        if (allFoundValues.distinct().size > 1) {
            logger.warn(
                "Difference found for video property '$propertyName'. Normalized values found: ${
                    allFoundValues.joinToString("', '", "'", "'")
                }. Selected value (first found original): '$firstFoundValue'."
            )
        }

        return firstFoundValue
    }

    private fun normalizeValue(value: String): String {
        return when (value.lowercase().trim()) {
            "pq" -> "smpte2084"
            "bt.2020" -> "bt2020"
            "bt.2020 non-constant" -> "bt2020nc"
            "limited" -> "tv"
            "full" -> "pc"
            else -> value
        }
    }
}
