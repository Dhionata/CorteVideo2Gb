package video.reencode.hdr.tenplus

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonWriter
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.slf4j.LoggerFactory

/**
 * Converts Dolby Vision RPU metadata (exported as JSON by dovi_tool) into HDR10+ metadata JSON
 * (compatible with hdr10plus_tool inject).
 *
 * This is an approximation: DoVi L1 min/max/avg PQ values are mapped to HDR10+ MaxScl, AverageRGB,
 * and percentile distributions. DoVi L2 trim parameters are mapped to Bézier tone-mapping curves.
 *
 * PQ ↔ nits conversion follows SMPTE ST 2084 (Perceptual Quantizer EOTF).
 */
class DoviRpuToHdr10PlusConverter {

    companion object {
        private val logger = LoggerFactory.getLogger(DoviRpuToHdr10PlusConverter::class.java)

        // SMPTE ST 2084 constants
        private const val M1 = 2610.0 / 16384.0
        private const val M2 = 2523.0 / 32.0
        private const val C1 = 3424.0 / 4096.0
        private const val C2 = 2413.0 / 128.0
        private const val C3 = 2132.0 / 128.0

        // HDR10+ standard percentile indices
        private val PERCENTILE_INDICES = intArrayOf(1, 5, 10, 25, 50, 75, 90, 95, 99)

        // HDR10+ default target display luminance (nits)
        private const val DEFAULT_TARGET_MAX_LUMINANCE = 1000
    }

    /**
     * Converts a DoVi RPU export JSON file to an HDR10+ metadata JSON file.
     *
     * @param rpuJsonFile The input file from `dovi_tool export -d all=...`
     * @param hdr10PlusOutputFile The output file for `hdr10plus_tool inject -j ...`
     * @return Number of frames processed
     */
    fun convert(rpuJsonFile: File, hdr10PlusOutputFile: File): Int {
        logger.info("Reading DoVi RPU JSON (Streaming) from: ${rpuJsonFile.absolutePath}")

        var frameIndex = 0
        var convertedCount = 0
        val gson = GsonBuilder().setPrettyPrinting().create()

        JsonReader(BufferedReader(FileReader(rpuJsonFile))).use { reader ->
            JsonWriter(BufferedWriter(FileWriter(hdr10PlusOutputFile))).use { writer ->
                writer.setIndent("  ")

                writer.beginObject() // Root object

                // 1. JSONInfo
                writer.name("JSONInfo")
                writer.beginObject()
                writer.name("HDR10plusProfile").value("B")
                writer.name("Version").value("1.0")
                writer.endObject()

                // 2. SceneInfo array
                writer.name("SceneInfo")
                writer.beginArray()

                reader.beginArray()
                while (reader.hasNext()) {
                    val rpuFrame = JsonParser.parseReader(reader).asJsonObject
                    val hdr10PlusFrame = convertFrame(rpuFrame, frameIndex)
                    if (hdr10PlusFrame != null) {
                        gson.toJson(hdr10PlusFrame, writer)
                        convertedCount++
                    }
                    frameIndex++
                }
                reader.endArray()

                writer.endArray() // End SceneInfo

                // 3. SceneInfoSummary
                writer.name("SceneInfoSummary")
                writer.beginObject()
                writer.name("SceneFirstFrameIndex")
                writer.beginArray()
                writer.value(0)
                writer.endArray()
                writer.name("SceneFrameNumbers")
                writer.beginArray()
                writer.value(convertedCount)
                writer.endArray()
                writer.endObject()

                // 4. ToolInfo
                writer.name("ToolInfo")
                writer.beginObject()
                writer.name("Tool").value("CorteVideo2Gb-DoviConverter")
                writer.name("Version").value("1.0.0")
                writer.endObject()

                writer.endObject() // End root object
            }
        }

        logger.info(
            "Successfully converted $convertedCount frames to HDR10+ JSON: ${hdr10PlusOutputFile.absolutePath}"
        )
        return convertedCount
    }

    /**
     * Converts a single DoVi RPU frame to an HDR10+ scene info entry.
     *
     * @param rpuFrame The RPU frame JSON object from the exported array
     * @param frameIndex The frame index for logging
     * @return The HDR10+ frame JSON object, or null if L1 data is missing
     */
    private fun convertFrame(rpuFrame: JsonObject, frameIndex: Int): JsonObject? {
        // Navigate to the level blocks within the RPU
        val vdrDmData = rpuFrame.getAsJsonObject("vdr_dm_data") ?: return null

        // Try cmv29 first, then cmv40
        val levelBlocks = extractLevelBlocks(vdrDmData) ?: return null

        // Extract L1 (required for conversion)
        val l1 = extractLevel1(levelBlocks)
        if (l1 == null) {
            logger.warn("Frame $frameIndex: No L1 data found, skipping.")
            return null
        }

        // Extract L2 (optional, for Bézier curves)
        val l2 = extractLevel2(levelBlocks)

        // Extract L6 (optional, for target luminance)
        val l6 = extractLevel6(levelBlocks)

        // Convert PQ values to nits
        val minNits = pqToNits(l1.minPq)
        val maxNits = pqToNits(l1.maxPq)
        val avgNits = pqToNits(l1.avgPq)

        // Build the HDR10+ frame
        val frame = JsonObject()
        frame.addProperty("NumberOfWindows", 1)

        // Target display luminance
        val targetMaxLum =
            l6?.maxDisplayMasteringLuminance?.coerceAtMost(10000)
                ?: DEFAULT_TARGET_MAX_LUMINANCE
        frame.addProperty("TargetedSystemDisplayMaximumLuminance", targetMaxLum)

        // Luminance parameters
        val lumParams = JsonObject()

        // MaxScl: max source content light level per color component (in nits × 10)
        // Since we don't have per-channel data from DoVi L1, use the max PQ value for all channels
        val maxSclValue = (maxNits * 10.0).toInt().coerceIn(0, 100000)
        val maxSclArray = JsonArray()
        maxSclArray.add(maxSclValue)
        maxSclArray.add(maxSclValue)
        maxSclArray.add(maxSclValue)
        lumParams.add("MaxScl", maxSclArray)

        // AverageRGB: average max RGB (in nits × 10)
        val avgRgbValue = (avgNits * 10.0).toInt().coerceIn(0, 100000)
        lumParams.addProperty("AverageRGB", avgRgbValue)

        // Percentile distribution
        val distributions = JsonObject()
        val distIndexArray = JsonArray()
        val distValueArray = JsonArray()

        val percentileValues = estimatePercentiles(minNits, maxNits, avgNits)
        for (j in PERCENTILE_INDICES.indices) {
            distIndexArray.add(PERCENTILE_INDICES[j])
            // Values are in nits × 10
            distValueArray.add((percentileValues[j] * 10.0).toInt().coerceIn(0, 100000))
        }
        distributions.add("DistributionIndex", distIndexArray)
        distributions.add("DistributionValues", distValueArray)
        lumParams.add("LuminanceDistributions", distributions)

        frame.add("LuminanceParameters", lumParams)

        // Bézier curve data
        val bezierData = generateBezierCurve(l2, avgNits, targetMaxLum)
        frame.add("BezierCurveData", bezierData)

        // Frame indices (required by hdr10plus_tool)
        frame.addProperty("SceneFrameIndex", frameIndex)
        frame.addProperty("SceneId", 0) // Treat entire video as one scene
        frame.addProperty("SequenceFrameIndex", frameIndex)

        return frame
    }

    // ── DoVi level extraction ──────────────────────────────────────────────

    private data class Level1Data(val minPq: Int, val maxPq: Int, val avgPq: Int)

    private data class Level2Data(
        val targetMaxPq: Int,
        val trimSlope: Int,
        val trimOffset: Int,
        val trimPower: Int,
        val trimChromaWeight: Int,
        val trimSaturationGain: Int,
        val msWeight: Int,
    )

    private data class Level6Data(
        val maxDisplayMasteringLuminance: Int,
        val minDisplayMasteringLuminance: Int,
        val maxContentLightLevel: Int,
        val maxFrameAverageLightLevel: Int,
    )

    /** Extracts the level blocks array from VDR DM data (supports both CMv2.9 and CMv4.0). */
    private fun extractLevelBlocks(vdrDmData: JsonObject): JsonArray? {
        // Try cmv29_metadata first
        val cmv29 = vdrDmData.getAsJsonObject("cmv29_metadata")
        if (cmv29 != null) {
            val blocks = cmv29.getAsJsonArray("ext_metadata_blocks")
            if (blocks != null && blocks.size() > 0) return blocks
        }

        // Try cmv40_metadata
        val cmv40 = vdrDmData.getAsJsonObject("cmv40_metadata")
        if (cmv40 != null) {
            val blocks = cmv40.getAsJsonArray("ext_metadata_blocks")
            if (blocks != null && blocks.size() > 0) return blocks
        }

        return null
    }

    /** Extracts Level 1 (dynamic range analysis) from the level blocks. */
    private fun extractLevel1(levelBlocks: JsonArray): Level1Data? {
        for (block in levelBlocks) {
            val obj = block.asJsonObject
            val l1 = obj.getAsJsonObject("Level1") ?: continue
            return Level1Data(
                l1.get("min_pq").asInt,
                l1.get("max_pq").asInt,
                l1.get("avg_pq").asInt
            )
        }
        return null
    }

    /** Extracts Level 2 (trim parameters) from the level blocks. */
    private fun extractLevel2(levelBlocks: JsonArray): Level2Data? {
        for (block in levelBlocks) {
            val obj = block.asJsonObject
            val l2 = obj.getAsJsonObject("Level2") ?: continue
            return Level2Data(
                l2.get("target_max_pq").asInt,
                l2.get("trim_slope").asInt,
                l2.get("trim_offset").asInt,
                l2.get("trim_power").asInt,
                l2.get("trim_chroma_weight").asInt,
                l2.get("trim_saturation_gain").asInt,
                l2.get("ms_weight").asInt
            )
        }
        return null
    }

    /** Extracts Level 6 (static HDR10 metadata) from the level blocks. */
    private fun extractLevel6(levelBlocks: JsonArray): Level6Data? {
        for (block in levelBlocks) {
            val obj = block.asJsonObject
            val l6 = obj.getAsJsonObject("Level6") ?: continue
            return Level6Data(
                l6.get("max_display_mastering_luminance").asInt,
                l6.get("min_display_mastering_luminance").asInt,
                l6.get("max_content_light_level").asInt,
                l6.get("max_frame_average_light_level").asInt
            )
        }
        return null
    }

    // ── PQ ↔ Nits conversion (SMPTE ST 2084) ────────────────────────────

    /**
     * Converts a 12-bit PQ value to linear light in nits using the SMPTE ST 2084 EOTF.
     *
     * @param pq12bit PQ value in 12-bit range (0–4095)
     * @return Luminance in nits (0–10000)
     */
    private fun pqToNits(pq12bit: Int): Double {
        val n = pq12bit.toDouble() / 4095.0 // Normalize to 0-1
        if (n <= 0.0) return 0.0

        val nm2 = n.pow(1.0 / M2)
        val numerator = max(nm2 - C1, 0.0)
        val denominator = C2 - C3 * nm2

        if (denominator <= 0.0) return 0.0

        return 10000.0 * (numerator / denominator).pow(1.0 / M1)
    }

    // ── Percentile estimation ────────────────────────────────────────────

    /**
     * Estimates brightness percentile distribution from min/max/avg luminance values. Uses a
     * log-normal distribution model: most natural scenes have a log-normal brightness distribution,
     * making this a reasonable approximation when only summary statistics are available.
     *
     * @param minNits Minimum luminance in nits
     * @param maxNits Maximum luminance in nits
     * @param avgNits Average luminance in nits
     * @return Array of percentile values in nits, corresponding to PERCENTILE_INDICES
     */
    private fun estimatePercentiles(
        minNits: Double,
        maxNits: Double,
        avgNits: Double,
    ): DoubleArray {
        val result = DoubleArray(PERCENTILE_INDICES.size)

        // Safety: if max is essentially 0, return zeros
        if (maxNits < 0.001) {
            return result
        }

        // Clamp avg to be within [min, max]
        val safeAvg = avgNits.coerceIn(minNits, maxNits)
        val range = maxNits - minNits

        if (range < 0.001) {
            // Flat scene: all percentiles are the same
            result.fill(maxNits)
            return result
        }

        // Estimate the distribution shape using the position of avg between min and max.
        // avgPosition ∈ (0, 1) indicates where the average sits in the range.
        // Low avgPosition → dark scene (most values near min, right-skewed)
        // High avgPosition → bright scene (most values near max, left-skewed)
        val avgPosition = (safeAvg - minNits) / range

        // Use a power-law CDF to estimate percentiles.
        // The shape parameter controls how the values are distributed:
        //   shape < 1 → concentrated near min (dark scenes)
        //   shape > 1 → concentrated near max (bright scenes)
        //   shape = 1 → uniform distribution
        //
        // We derive shape from avgPosition: for a power-law with CDF F(x) = x^shape on [0,1],
        // the mean is shape/(shape+1). So shape = avgPosition/(1-avgPosition).
        val shape =
            if (avgPosition > 0.01 && avgPosition < 0.99) {
                (avgPosition / (1.0 - avgPosition)).coerceIn(0.1, 10.0)
            } else if (avgPosition <= 0.01) {
                0.1 // Very dark scene
            } else {
                10.0 // Very bright scene
            }

        for (i in PERCENTILE_INDICES.indices) {
            val p = PERCENTILE_INDICES[i] / 100.0

            // Inverse CDF of power-law: x = p^(1/shape)
            val normalized = p.pow(1.0 / shape)
            result[i] = (minNits + normalized * range).coerceIn(minNits, maxNits)
        }

        return result
    }

    // ── Bézier curve generation ──────────────────────────────────────────

    /**
     * Generates HDR10+ Bézier tone-mapping curve data.
     *
     * When DoVi L2 trim data is available, the curve parameters are derived from the trim
     * slope/offset/power values. Otherwise, a default curve is generated based on the content's max
     * and average brightness relative to the target display.
     *
     * HDR10+ Bézier encoding:
     * - KneePointX/Y: 12-bit values (0–4095), representing PQ-encoded luminance
     * - Anchors: 10-bit values (0–1023), normalized Bézier control points
     *
     * @param l2 Optional DoVi Level 2 trim data
     * @param avgNits Average content luminance in nits
     * @param targetMaxLum Target display maximum luminance in nits
     * @return JsonObject with Bézier curve data
     */
    private fun generateBezierCurve(
        l2: Level2Data?,
        avgNits: Double,
        targetMaxLum: Int,
    ): JsonObject {
        val result = JsonObject()
        val numAnchors = 9 // Standard for HDR10+

        if (l2 != null) {
            // Derive from DoVi L2 trim parameters
            // DoVi L2 uses 12-bit values centered at 2048 (neutral).
            // slope: gain (2048 = 1.0), range 0-4095
            // offset: shift (2048 = 0.0), range 0-4095
            // power: gamma (2048 = 1.0), range 0-4095

            val slope = l2.trimSlope.toDouble() / 2048.0 // Normalized: 1.0 = neutral
            val offset = (l2.trimOffset.toDouble() - 2048.0) / 2048.0 // Normalized: 0.0 = neutral
            val power = l2.trimPower.toDouble() / 2048.0 // Normalized: 1.0 = neutral (gamma)

            // KneePoint: the transition point in PQ space
            // Use the average brightness as the knee point X
            val kneeNits = avgNits.coerceIn(0.01, 10000.0)
            val kneePointX = nitsToPq12bit(kneeNits)

            // KneePoint Y: where the knee maps to on the output (affected by slope)
            val mappedKnee =
                (kneeNits * slope + offset * targetMaxLum).coerceIn(
                    0.0,
                    targetMaxLum.toDouble()
                )
            val kneePointY = nitsToPq12bit(mappedKnee)

            result.addProperty("KneePointX", kneePointX)
            result.addProperty("KneePointY", kneePointY)

            // Generate Bézier anchors (10-bit values, 0-1023)
            // These define the curve shape from knee point to max
            val anchors = JsonArray()
            for (i in 0 until numAnchors) {
                val t = (i + 1).toDouble() / (numAnchors + 1) // 0 < t < 1
                // Apply power curve (gamma) to shape the Bézier
                val anchorValue = t.pow(power) * slope
                val anchor10bit = (anchorValue * 1023.0).toInt().coerceIn(0, 1023)
                anchors.add(anchor10bit)
            }
            result.add("Anchors", anchors)
        } else {
            // Generate default curve from content statistics
            // The knee point is typically where the content's average brightness meets
            // the display's ability to reproduce it

            val kneeNits = avgNits.coerceIn(0.01, 10000.0)
            val kneePointX = nitsToPq12bit(kneeNits)
            val kneePointY = nitsToPq12bit(min(kneeNits, targetMaxLum.toDouble()))

            result.addProperty("KneePointX", kneePointX)
            result.addProperty("KneePointY", kneePointY)

            // Default S-curve anchors - gentle tone mapping
            val anchors = JsonArray()
            for (i in 0 until numAnchors) {
                val t = (i + 1).toDouble() / (numAnchors + 1)
                // Slight roll-off at the top for natural-looking highlights
                val anchorValue = t.pow(0.9) // Gentle curve
                val anchor10bit = (anchorValue * 1023.0).toInt().coerceIn(0, 1023)
                anchors.add(anchor10bit)
            }
            result.add("Anchors", anchors)
        }

        return result
    }

    /**
     * Converts luminance in nits to a 12-bit PQ value using the SMPTE ST 2084 inverse EOTF.
     *
     * @param nits Luminance in nits (0–10000)
     * @return PQ value in 12-bit range (0–4095)
     */
    private fun nitsToPq12bit(nits: Double): Int {
        val y = (nits / 10000.0).coerceIn(0.0, 1.0) // Normalize to 0-1
        if (y <= 0.0) return 0

        val ym1 = y.pow(M1)
        val numerator = C1 + C2 * ym1
        val denominator = 1.0 + C3 * ym1

        val n = (numerator / denominator).pow(M2)
        return (n * 4095.0).toInt().coerceIn(0, 4095)
    }
}
