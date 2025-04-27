package video.reencode.hdr

import data.streams.Streams
import java.io.File
import java.util.logging.Logger

class DefaultHdrDetector(private val streamsImplementations: Set<Streams>) : HdrDetector {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun detectHdrType(file: File): HdrType {
        val videoStreamMaps = streamsImplementations.map { it.getVideoStream(file) }

        if (videoStreamMaps.isEmpty()) {
            logger.warning("Could not retrieve video stream info from any provider for file ${file.name}. Probably empty or not a video file.")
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
                logger.warning {
                    "Potential metadata inconsistency: Merged Transfer/Primaries suggest HDR ($colorTransfer/$colorPrimaries), but merged Color Space is '$colorSpace' (expected 'bt2020nc' for common HDR). Proceeding based on Transfer/Primaries."
                }
            } else if (colorSpace == null || colorSpace == "unknown") {
                logger.fine { "Merged Transfer/Primaries suggest HDR, but merged Color Space tag is missing or unknown. Relying on Transfer/Primaries." }
            }
        } else {
            if (colorSpace == "bt2020nc") {
                logger.warning {
                    "Potential metadata inconsistency: Merged Transfer/Primaries suggest SDR or are missing/invalid ($colorTransfer/$colorPrimaries), but merged Color Space is 'bt2020nc' (typical for HDR). Proceeding based on Transfer/Primaries (likely SDR)."
                }
            }
        }

        if (!isLikelyHDRBasedOnTransferPrimaries) {
            return HdrType.SDR
        }

        if (hdrFormatString?.contains("Dolby Vision", true) == true) {
            logger.fine { "Dolby Vision detected based on merged format string: $hdrFormatString" }
            return HdrType.DOLBY_VISION
        }

        if (hdrFormatString != null && hdrFormatString.contains("HDR10+", true) || hdrFormatString?.contains("SMPTE ST 2094 App 4", true) == true) {
            logger.fine { "HDR10+ detected based on merged format string or side data." }
            return HdrType.HDR10_PLUS
        }

        if (colorTransfer == "arib-std-b67") {
            logger.fine { "HLG detected based on merged color_transfer 'arib-std-b67'." }
            return HdrType.HLG
        }

        if (!masteringDisplayMetadata.isNullOrBlank() || !maxCLL.isNullOrBlank()) {
            logger.fine { "HDR10 (static metadata) detected based on merged mastering display or maxCLL presence." }
            return HdrType.HDR10
        }

        logger.fine { "Basic HDR (BT.2020/PQ) detected without clear static/dynamic metadata or specific HLG transfer from merged data. Assuming HDR10 base." }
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
            logger.warning(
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
