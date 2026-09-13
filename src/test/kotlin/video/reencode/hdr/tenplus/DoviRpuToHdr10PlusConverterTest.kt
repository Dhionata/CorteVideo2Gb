package video.reencode.hdr.tenplus

import kotlinx.serialization.json.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import java.nio.file.Files

class DoviRpuToHdr10PlusConverterTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `converts every RPU frame and rebuilds scene indexes`() {
        val converter = DoviRpuToHdr10PlusConverter()
        val targetPq = converter.nitsToPqForTest(1000.0)
        val rpu = temporaryJson(
            """[
              ${frame(0, targetPq)},
              ${frame(0, targetPq)},
              ${frame(1, targetPq)}
            ]"""
        )
        val output = Files.createTempFile("hdr10plus", ".json").toFile()

        try {
            assertEquals(3, converter.convert(rpu, output))
            val root = json.parseToJsonElement(output.readText()).jsonObject
            val sceneInfo = root.getValue("SceneInfo").jsonArray
            assertEquals(3, sceneInfo.size)
            assertEquals(listOf(0, 0, 1), sceneInfo.map { it.jsonObject.getValue("SceneId").jsonPrimitive.intOrNull })
            assertEquals(listOf(0, 1, 0), sceneInfo.map { it.jsonObject.getValue("SceneFrameIndex").jsonPrimitive.intOrNull })
            assertEquals(listOf(0, 2), root.getValue("SceneInfoSummary").jsonObject.getValue("SceneFirstFrameIndex").jsonArray.map { it.jsonPrimitive.intOrNull })
            assertEquals(listOf(2, 1), root.getValue("SceneInfoSummary").jsonObject.getValue("SceneFrameNumbers").jsonArray.map { it.jsonPrimitive.intOrNull })
            assertEquals(9, sceneInfo[0].jsonObject.getValue("BezierCurveData").jsonObject.getValue("Anchors").jsonArray.size)
        } finally {
            rpu.delete()
            output.delete()
        }
    }

    @Test
    fun `reuses previous metadata only within the same scene`() {
        val converter = DoviRpuToHdr10PlusConverter()
        val targetPq = converter.nitsToPqForTest(1000.0)
        val rpu = temporaryJson(
            """[
              ${frame(0, targetPq)},
              {"vdr_dm_data": {"scene_refresh_flag": 0}},
              ${frame(0, targetPq)}
            ]"""
        )
        val output = Files.createTempFile("hdr10plus", ".json").toFile()

        try {
            assertEquals(3, converter.convert(rpu, output))
        } finally {
            rpu.delete()
            output.delete()
        }
    }

    @Test
    fun `fails instead of dropping the first frame without L1`() {
        val converter = DoviRpuToHdr10PlusConverter()
        val rpu = temporaryJson("[{\"vdr_dm_data\": {\"scene_refresh_flag\": 0}}]")
        val output = Files.createTempFile("hdr10plus", ".json").toFile()

        try {
            assertThrows(IllegalArgumentException::class.java) { converter.convert(rpu, output) }
        } finally {
            rpu.delete()
            output.delete()
        }
    }

    @Test
    fun `ST 2084 conversion round trips representative luminance`() {
        val converter = DoviRpuToHdr10PlusConverter()
        assertEquals(0.0, converter.pqToNitsForTest(0), 0.0001)
        assertEquals(1000.0, converter.pqToNitsForTest(converter.nitsToPqForTest(1000.0)), 2.0)
        assertTrue(converter.pqToNitsForTest(4095) >= 9999.0)
    }

    private fun frame(sceneRefresh: Int, targetPq: Int): String =
        """{"vdr_dm_data":{"scene_refresh_flag":$sceneRefresh,"cmv29_metadata":{"ext_metadata_blocks":[{"Level1":{"min_pq":500,"max_pq":3200,"avg_pq":1800}},{"Level2":{"target_max_pq":$targetPq,"trim_slope":2048,"trim_offset":2048,"trim_power":2048}}]}}}"""

    private fun temporaryJson(content: String) =
        Files.createTempFile("rpu", ".json").toFile().apply { writeText(content) }
}
