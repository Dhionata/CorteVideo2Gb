package video.reencode.hdr.tenplus

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.*
import org.slf4j.LoggerFactory
import java.io.BufferedWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileWriter
import java.util.*
import kotlin.math.*

/**
 * Converts dovi_tool RPU JSON into the Profile B JSON accepted by hdr10plus_tool.
 *
 * This is intentionally an approximation: DoVi and HDR10+ expose different metadata models.
 * The converter keeps one HDR10+ scene entry per RPU frame and never silently drops a frame.
 */
class DoviRpuToHdr10PlusConverter {
    companion object {
        private val logger = LoggerFactory.getLogger(DoviRpuToHdr10PlusConverter::class.java)

        // SMPTE ST 2084 constants.
        private const val M1 = 2610.0 / 16384.0
        private const val M2 = 2523.0 / 32.0
        private const val C1 = 3424.0 / 4096.0
        private const val C2 = 2413.0 / 128.0
        private const val C3 = 2392.0 / 128.0

        private val PERCENTILE_INDICES = intArrayOf(1, 5, 10, 25, 50, 75, 90, 95, 99)
        private const val DEFAULT_TARGET_MAX_LUMINANCE = 1000
        private const val PQ_MAX = 4095
    }

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        prettyPrintIndent = "  "
    }

    /**
     * Converts the exported RPU frame array into HDR10+ Profile B JSON.
     *
     * @return the number of RPU frames represented in the generated metadata.
     */
    @OptIn(ExperimentalSerializationApi::class)
    fun convert(rpuJsonFile: File, hdr10PlusOutputFile: File): Int {
        require(rpuJsonFile.isFile && rpuJsonFile.length() > 0L) {
            "O JSON RPU não existe ou está vazio: ${rpuJsonFile.name}"
        }

        val partialOutput = File(
            hdr10PlusOutputFile.parentFile ?: rpuJsonFile.parentFile,
            "${hdr10PlusOutputFile.name}.part",
        )
        if (partialOutput.exists()) partialOutput.delete()

        var frameIndex = 0
        var convertedCount = 0
        var sceneId = 0
        var sceneFrameIndex = 0
        val sceneFirstFrameIndexes = mutableListOf(0)
        val sceneFrameNumbers = mutableListOf(0)
        var previousValues: FrameValues? = null

        try {
            FileInputStream(rpuJsonFile).use { inputStream ->
                val framesSequence = json.decodeToSequence<JsonObject>(inputStream, DecodeSequenceMode.ARRAY_WRAPPED)
                BufferedWriter(FileWriter(partialOutput)).use { writer ->
                    writer.write("{\n")
                    writer.write("  \"JSONInfo\": {\n")
                    writer.write("    \"HDR10plusProfile\": \"B\",\n")
                    writer.write("    \"Version\": \"1.0\"\n")
                    writer.write("  },\n")
                    writer.write("  \"SceneInfo\": [\n")

                    var firstFrame = true
                    for (rpuFrame in framesSequence) {
                        val sceneRefresh = hasSceneRefreshFlag(rpuFrame)
                        if (frameIndex > 0 && sceneRefresh) {
                            sceneId++
                            sceneFrameIndex = 0
                            sceneFirstFrameIndexes += frameIndex
                            sceneFrameNumbers += 0
                        }

                        val values = extractFrameValues(rpuFrame)
                        val frameValues = when {
                            values != null -> values
                            previousValues != null && !sceneRefresh -> previousValues!!
                            else -> throw IllegalArgumentException(
                                "Frame $frameIndex não contém Level 1 completo e não pode reutilizar metadata com segurança."
                            )
                        }
                        previousValues = frameValues

                        val hdr10PlusFrame = convertFrame(
                            frameValues = frameValues,
                            frameIndex = frameIndex,
                            sceneId = sceneId,
                            sceneFrameIndex = sceneFrameIndex,
                        )
                        if (!firstFrame) writer.write(",\n")
                        firstFrame = false
                        writer.write(indent(json.encodeToString(hdr10PlusFrame), "    "))

                        convertedCount++
                        sceneFrameIndex++
                        sceneFrameNumbers[sceneFrameNumbers.lastIndex]++
                        frameIndex++
                    }

                    require(convertedCount > 0) {
                        "O RPU não contém frames com Level 1 utilizável."
                    }

                    writer.write("\n  ],\n")
                    writer.write("  \"SceneInfoSummary\": {\n")
                    writer.write("    \"SceneFirstFrameIndex\": ${sceneFirstFrameIndexes.toJsonArray()},\n")
                    writer.write("    \"SceneFrameNumbers\": ${sceneFrameNumbers.toJsonArray()}\n")
                    writer.write("  },\n")
                    writer.write("  \"ToolInfo\": {\n")
                    writer.write("    \"Tool\": \"CorteVideo2Gb-DoviConverter\",\n")
                    writer.write("    \"Version\": \"2.0.0\"\n")
                    writer.write("  }\n")
                    writer.write("}\n")
                }
            }

            validateOutputJson(partialOutput, convertedCount, sceneFirstFrameIndexes, sceneFrameNumbers)
            if (hdr10PlusOutputFile.exists() && !hdr10PlusOutputFile.delete()) {
                throw IllegalStateException("Não foi possível substituir o JSON HDR10+ temporário.")
            }
            check(partialOutput.renameTo(hdr10PlusOutputFile)) {
                "Não foi possível publicar o JSON HDR10+ convertido."
            }
        } finally {
            if (partialOutput.exists()) partialOutput.delete()
        }

        logger.info(
            "Converted {} RPU frames to HDR10+ JSON: {}",
            convertedCount,
            hdr10PlusOutputFile.absolutePath,
        )
        return convertedCount
    }

    private data class FrameValues(
        val l1: Level1Data,
        val l2: Level2Data?,
        val targetMaxLum: Int,
    )

    private data class Level1Data(val minPq: Int, val maxPq: Int, val avgPq: Int)

    private data class Level2Data(
        val targetMaxPq: Int,
        val trimSlope: Int,
        val trimOffset: Int,
        val trimPower: Int,
    )

    private fun extractFrameValues(rpuFrame: JsonObject): FrameValues? {
        val vdrDmData = rpuFrame["vdr_dm_data"]?.jsonObject ?: return null
        val levelBlocks = extractLevelBlocks(vdrDmData) ?: return null
        val l1 = extractLevel1(levelBlocks) ?: return null
        val l2Candidates = extractLevel2Candidates(levelBlocks)
        val selectedL2 = l2Candidates.minByOrNull { candidate ->
            abs(pqToNits(candidate.targetMaxPq) - DEFAULT_TARGET_MAX_LUMINANCE)
        }
        val targetMaxLum = selectedL2?.let { pqToNits(it.targetMaxPq).roundToInt() }
            ?.coerceIn(100, 10_000)
            ?: DEFAULT_TARGET_MAX_LUMINANCE
        return FrameValues(l1, selectedL2, targetMaxLum)
    }

    private fun convertFrame(
        frameValues: FrameValues,
        frameIndex: Int,
        sceneId: Int,
        sceneFrameIndex: Int,
    ): JsonObject {
        val minNits = pqToNits(frameValues.l1.minPq)
        val maxNits = pqToNits(frameValues.l1.maxPq)
        val avgNits = pqToNits(frameValues.l1.avgPq)
        val maxSclValue = toHdr10PlusLuminance(maxNits)
        val avgRgbValue = toHdr10PlusLuminance(avgNits)
        val percentileValues = estimatePercentiles(minNits, maxNits, avgNits)
        val bezierData = generateBezierCurve(frameValues.l2, avgNits, frameValues.targetMaxLum)

        return buildJsonObject {
            put("NumberOfWindows", 1)
            put("TargetedSystemDisplayMaximumLuminance", frameValues.targetMaxLum)
            putJsonObject("LuminanceParameters") {
                putJsonArray("MaxScl") {
                    // DoVi exposes a scalar L1 maximum; replicate it across RGB as an explicit approximation.
                    add(maxSclValue)
                    add(maxSclValue)
                    add(maxSclValue)
                }
                put("AverageRGB", avgRgbValue)
                putJsonObject("LuminanceDistributions") {
                    putJsonArray("DistributionIndex") {
                        PERCENTILE_INDICES.forEach { add(it) }
                    }
                    putJsonArray("DistributionValues") {
                        percentileValues.forEach { add(toHdr10PlusLuminance(it)) }
                    }
                }
            }
            put("BezierCurveData", bezierData)
            put("SceneFrameIndex", sceneFrameIndex)
            put("SceneId", sceneId)
            put("SequenceFrameIndex", frameIndex)
        }
    }

    private fun extractLevelBlocks(vdrDmData: JsonObject): JsonArray? {
        val cmv29 = vdrDmData["cmv29_metadata"]?.jsonObject
        val cmv40 = vdrDmData["cmv40_metadata"]?.jsonObject
        return sequenceOf(cmv29, cmv40)
            .filterNotNull()
            .mapNotNull { it["ext_metadata_blocks"]?.jsonArray }
            .firstOrNull { it.isNotEmpty() }
    }

    private fun extractLevel1(levelBlocks: JsonArray): Level1Data? {
        val l1 = levelBlocks.asSequence()
            .mapNotNull { it.jsonObject["Level1"]?.jsonObject }
            .firstOrNull() ?: return null
        val minPq = l1.number("min_pq") ?: return null
        val maxPq = l1.number("max_pq") ?: return null
        val avgPq = l1.number("avg_pq") ?: return null
        val safeMin = minPq.coerceIn(0, PQ_MAX)
        val safeMax = max(maxPq, safeMin).coerceIn(0, PQ_MAX)
        val safeAvg = avgPq.coerceIn(safeMin, safeMax)
        return Level1Data(safeMin, safeMax, safeAvg)
    }

    private fun extractLevel2Candidates(levelBlocks: JsonArray): List<Level2Data> {
        return levelBlocks.mapNotNull { block ->
            val l2 = block.jsonObject["Level2"]?.jsonObject ?: return@mapNotNull null
            val target = l2.number("target_max_pq") ?: return@mapNotNull null
            Level2Data(
                targetMaxPq = target.coerceIn(0, PQ_MAX),
                trimSlope = l2.number("trim_slope")?.coerceIn(0, PQ_MAX) ?: 2048,
                trimOffset = l2.number("trim_offset")?.coerceIn(0, PQ_MAX) ?: 2048,
                trimPower = l2.number("trim_power")?.coerceIn(0, PQ_MAX) ?: 2048,
            )
        }
    }

    private fun hasSceneRefreshFlag(element: JsonElement): Boolean {
        return findPrimitive(element, setOf("scene_refresh_flag", "scene_refresh"))?.let { value ->
            value.equals("true", ignoreCase = true) || value.toIntOrNull() == 1
        } == true
    }

    private fun findPrimitive(element: JsonElement, keys: Set<String>): String? {
        return when (element) {
            is JsonObject -> element.entries.firstNotNullOfOrNull { (key, value) ->
                if (key.lowercase(Locale.ROOT) in keys) value.jsonPrimitive.contentOrNull
                else findPrimitive(value, keys)
            }

            is JsonArray -> element.firstNotNullOfOrNull { findPrimitive(it, keys) }
            else -> null
        }
    }

    private fun JsonObject.number(key: String): Int? =
        this[key]?.jsonPrimitive?.content?.toIntOrNull()

    private fun estimatePercentiles(minNits: Double, maxNits: Double, avgNits: Double): DoubleArray {
        val result = DoubleArray(PERCENTILE_INDICES.size)
        val safeMin = minNits.coerceIn(0.0, 10_000.0)
        val safeMax = maxNits.coerceIn(safeMin, 10_000.0)
        if (safeMax < 0.001) return result
        val range = safeMax - safeMin
        if (range < 0.001) {
            result.fill(safeMax)
            return result
        }

        val avgPosition = ((avgNits.coerceIn(safeMin, safeMax) - safeMin) / range).coerceIn(0.0, 1.0)
        val shape = when {
            avgPosition <= 0.01 -> 0.1
            avgPosition >= 0.99 -> 10.0
            else -> (avgPosition / (1.0 - avgPosition)).coerceIn(0.1, 10.0)
        }
        var previous = safeMin
        for (index in PERCENTILE_INDICES.indices) {
            val p = PERCENTILE_INDICES[index] / 100.0
            val value = (safeMin + p.pow(1.0 / shape) * range).coerceIn(previous, safeMax)
            result[index] = value
            previous = value
        }
        return result
    }

    private fun generateBezierCurve(l2: Level2Data?, avgNits: Double, targetMaxLum: Int): JsonObject {
        val kneeNits = avgNits.coerceIn(0.01, 10_000.0)
        val kneePointX = nitsToPq12bit(kneeNits)
        val target = targetMaxLum.coerceIn(100, 10_000).toDouble()

        val (kneePointY, anchors) = if (l2 == null) {
            val values = monotonicAnchors { t -> t.pow(0.9) }
            nitsToPq12bit(min(kneeNits, target)) to values
        } else {
            val slope = (l2.trimSlope / 2048.0).coerceIn(0.25, 4.0)
            val offset = ((l2.trimOffset - 2048.0) / 2048.0).coerceIn(-1.0, 1.0)
            val power = (l2.trimPower / 2048.0).coerceIn(0.25, 4.0)
            val mappedKnee = (kneeNits * slope + offset * target).coerceIn(0.0, target)
            val values = monotonicAnchors { t -> (t.pow(power) * slope + offset).coerceIn(0.0, 1.0) }
            nitsToPq12bit(mappedKnee) to values
        }

        return buildJsonObject {
            put("KneePointX", kneePointX)
            put("KneePointY", kneePointY)
            putJsonArray("Anchors") { anchors.forEach { add(it) } }
        }
    }

    private fun monotonicAnchors(valueAt: (Double) -> Double): List<Int> {
        val result = mutableListOf<Int>()
        var previous = 0
        for (index in 0 until 9) {
            val t = (index + 1).toDouble() / 10.0
            val value = (valueAt(t) * 1023.0).roundToInt().coerceIn(previous, 1023)
            result += value
            previous = value
        }
        return result
    }

    private fun pqToNits(pq12bit: Int): Double {
        val n = pq12bit.coerceIn(0, PQ_MAX).toDouble() / PQ_MAX
        if (n <= 0.0) return 0.0
        val nm2 = n.pow(1.0 / M2)
        val numerator = max(nm2 - C1, 0.0)
        val denominator = C2 - C3 * nm2
        if (denominator <= 0.0) return 10_000.0
        return (10000.0 * (numerator / denominator).pow(1.0 / M1)).coerceIn(0.0, 10_000.0)
    }

    private fun nitsToPq12bit(nits: Double): Int {
        val y = (nits / 10_000.0).coerceIn(0.0, 1.0)
        if (y <= 0.0) return 0
        val ym1 = y.pow(M1)
        val n = ((C1 + C2 * ym1) / (1.0 + C3 * ym1)).pow(M2)
        return (n * PQ_MAX).roundToInt().coerceIn(0, PQ_MAX)
    }

    private fun toHdr10PlusLuminance(nits: Double): Int =
        (nits.coerceIn(0.0, 10_000.0) * 10.0).roundToInt().coerceIn(0, 100_000)

    private fun indent(value: String, prefix: String): String =
        value.lines().joinToString("\n") { "$prefix$it" }

    private fun List<Int>.toJsonArray(): String = joinToString(", ", prefix = "[", postfix = "]")

    private fun validateOutputJson(
        file: File,
        expectedFrames: Int,
        sceneFirstFrameIndexes: List<Int>,
        sceneFrameNumbers: List<Int>,
    ) {
        val root = json.parseToJsonElement(file.readText()).jsonObject
        require(root["JSONInfo"]?.jsonObject?.get("HDR10plusProfile")?.jsonPrimitive?.content == "B") {
            "JSON HDR10+ não está no Profile B esperado."
        }
        val sceneInfo = root["SceneInfo"]?.jsonArray
            ?: throw IllegalArgumentException("JSON HDR10+ não contém SceneInfo.")
        require(sceneInfo.size == expectedFrames) {
            "JSON HDR10+ contém ${sceneInfo.size} frames, mas eram esperados $expectedFrames."
        }
        require(sceneFirstFrameIndexes.size == sceneFrameNumbers.size) {
            "Resumo de cenas HDR10+ inconsistente."
        }
        val summaryStarts = sceneFirstFrameIndexes
        val summaryCounts = sceneFrameNumbers
        require(summaryStarts.firstOrNull() == 0 && summaryCounts.all { it > 0 }) {
            "Resumo de cenas HDR10+ inválido."
        }
        var summaryCursor = 0
        sceneInfo.forEachIndexed { index, element ->
            val frame = element.jsonObject
            val sequenceIndex = frame["SequenceFrameIndex"]?.jsonPrimitive?.intOrNull
            require(sequenceIndex == index) { "Frame HDR10+ fora de ordem no índice $index." }
            val sceneId = frame["SceneId"]?.jsonPrimitive?.intOrNull
                ?: throw IllegalArgumentException("Frame HDR10+ $index não possui SceneId.")
            require(sceneId in summaryStarts.indices) { "SceneId HDR10+ inválido no frame $index." }
            require(frame["SceneFrameIndex"]?.jsonPrimitive?.intOrNull != null) {
                "Frame HDR10+ $index não possui SceneFrameIndex."
            }
            val luminance = frame["LuminanceParameters"]?.jsonObject
                ?: throw IllegalArgumentException("Frame HDR10+ $index não contém luminance parameters.")
            val maxScl = luminance["MaxScl"]?.jsonArray
                ?: throw IllegalArgumentException("Frame HDR10+ $index não possui MaxScl.")
            require(maxScl.size == 3 && maxScl.all { it.jsonPrimitive.intOrNull in 0..100_000 }) {
                "MaxScl HDR10+ inválido no frame $index."
            }
            val averageRgb = luminance["AverageRGB"]?.jsonPrimitive?.intOrNull
            require(averageRgb in 0..100_000) { "AverageRGB HDR10+ inválido no frame $index." }
            val distributions = luminance["LuminanceDistributions"]?.jsonObject
                ?: throw IllegalArgumentException("Frame HDR10+ $index não possui distribuições.")
            val indexes = distributions["DistributionIndex"]?.jsonArray
                ?: throw IllegalArgumentException("Frame HDR10+ $index não possui índices de distribuição.")
            val values = distributions["DistributionValues"]?.jsonArray
                ?: throw IllegalArgumentException("Frame HDR10+ $index não possui valores de distribuição.")
            require(indexes.map { it.jsonPrimitive.intOrNull } == PERCENTILE_INDICES.toList()) {
                "Índices de distribuição HDR10+ inválidos no frame $index."
            }
            require(values.size == PERCENTILE_INDICES.size && values.all { it.jsonPrimitive.intOrNull in 0..100_000 }) {
                "Valores de distribuição HDR10+ inválidos no frame $index."
            }
            require(values.zipWithNext().all { (first, second) ->
                first.jsonPrimitive.intOrNull!! <= second.jsonPrimitive.intOrNull!!
            }) {
                "Valores de distribuição HDR10+ não monotônicos no frame $index."
            }
            val targetLuminance = frame["TargetedSystemDisplayMaximumLuminance"]?.jsonPrimitive?.intOrNull
            require(targetLuminance in 100..10_000) {
                "TargetedSystemDisplayMaximumLuminance inválido no frame $index."
            }
            val anchors = frame["BezierCurveData"]?.jsonObject?.get("Anchors")?.jsonArray
            require(anchors?.size == 9 && anchors.all { it.jsonPrimitive.intOrNull in 0..1_023 }) {
                "Frame HDR10+ $index possui anchors inválidos."
            }
            require(anchors.zipWithNext().all { (first, second) ->
                first.jsonPrimitive.intOrNull!! <= second.jsonPrimitive.intOrNull!!
            }) {
                "Anchors HDR10+ não monotônicos no frame $index."
            }
            val expectedSceneFrameIndex = index - summaryStarts[sceneId]
            require(frame["SceneFrameIndex"]?.jsonPrimitive?.intOrNull == expectedSceneFrameIndex) {
                "SceneFrameIndex HDR10+ inconsistente no frame $index."
            }
            if (index == summaryStarts[sceneId]) {
                require(summaryStarts[sceneId] == summaryCursor)
                summaryCursor += summaryCounts[sceneId]
            }
        }
        require(summaryCursor == expectedFrames) { "Resumo de cenas HDR10+ não cobre todos os frames." }
    }

    /** Exposed for deterministic unit tests of the ST 2084 implementation. */
    internal fun pqToNitsForTest(value: Int): Double = pqToNits(value)

    /** Exposed for deterministic unit tests of the ST 2084 implementation. */
    internal fun nitsToPqForTest(value: Double): Int = nitsToPq12bit(value)
}
