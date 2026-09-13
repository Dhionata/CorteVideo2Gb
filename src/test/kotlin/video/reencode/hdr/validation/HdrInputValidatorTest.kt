package video.reencode.hdr.validation

import data.command.CommandRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import video.reencode.hdr.HdrOperation
import java.io.File
import java.nio.file.Files

class HdrInputValidatorTest {
    @Test
    fun `accepts one CFR HEVC video in MKV`() {
        val file = temporaryFile(".mkv")
        try {
            val info = HdrInputValidator(ProbeRunner(validProbe("matroska,webm")))
                .validate(file, HdrOperation.TO_HDR10_PLUS_DYNAMIC)

            assertEquals(HdrContainer.MATROSKA, info.container)
            assertEquals("24000/1001", info.frameRate)
            assertEquals(3L, info.frameCount)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `extracts frame count from tags and duration`() {
        val file = temporaryFile(".mkv")
        try {
            val probeWithTags =
                """{"streams":[{"index":0,"codec_type":"video","codec_name":"hevc","avg_frame_rate":"24000/1001","r_frame_rate":"24000/1001","profile":"Main 10","tags":{"NUMBER_OF_FRAMES-eng":"2400"},"disposition":{"attached_pic":0}}],"format":{"format_name":"matroska,webm"}}"""
            val info = HdrInputValidator(ProbeRunner(probeWithTags)).validate(file, HdrOperation.TO_HDR10_PLUS_DYNAMIC)
            assertEquals(2400L, info.frameCount)

            val probeWithDuration =
                """{"streams":[{"index":0,"codec_type":"video","codec_name":"hevc","avg_frame_rate":"24/1","r_frame_rate":"24/1","duration":"10.0","profile":"Main 10","disposition":{"attached_pic":0}}],"format":{"format_name":"matroska,webm"}}"""
            val infoDuration = HdrInputValidator(ProbeRunner(probeWithDuration)).validate(file, HdrOperation.TO_HDR10)
            assertEquals(240L, infoDuration.frameCount)
        } finally {
            file.delete()
        }
    }

    @Test
    fun `rejects VFR metadata`() {
        val file = temporaryFile(".mp4")
        try {
            val probe = validProbe("mov,mp4,m4a,3gp,3g2,mj2").replace(
                "\"r_frame_rate\":\"24000/1001\"",
                "\"r_frame_rate\":\"60/1\"",
            )
            val exception = assertThrows(IllegalArgumentException::class.java) {
                HdrInputValidator(ProbeRunner(probe)).validate(file, HdrOperation.TO_HDR10)
            }
            assertEquals(true, exception.message!!.contains("frame rate variável"))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `rejects multiple primary video streams`() {
        val file = temporaryFile(".mp4")
        try {
            val probe = validProbe("mov,mp4,m4a,3gp,3g2,mj2").replace(
                "\"disposition\":{\"attached_pic\":0}}],\"format\"",
                "\"disposition\":{\"attached_pic\":0}},{\"index\":1,\"codec_type\":\"video\",\"codec_name\":\"hevc\",\"avg_frame_rate\":\"24000/1001\",\"r_frame_rate\":\"24000/1001\",\"nb_read_frames\":\"3\",\"disposition\":{\"attached_pic\":0}}],\"format\"",
            )
            val exception = assertThrows(IllegalArgumentException::class.java) {
                HdrInputValidator(ProbeRunner(probe)).validate(file, HdrOperation.TO_HDR10)
            }
            assertEquals(true, exception.message!!.contains("exatamente uma faixa"))
        } finally {
            file.delete()
        }
    }

    private fun temporaryFile(extension: String): File =
        Files.createTempFile("hdr-validator", extension).toFile().apply {
            writeBytes(byteArrayOf(1))
        }

    private fun validProbe(format: String): String =
        """{"streams":[{"index":0,"codec_type":"video","codec_name":"hevc","avg_frame_rate":"24000/1001","r_frame_rate":"24000/1001","nb_read_frames":"3","profile":"dvhe.08.06","disposition":{"attached_pic":0}}],"format":{"format_name":"$format"}}"""

    private class ProbeRunner(private val output: String) : CommandRunner {
        override fun runCommand(
            command: Array<String>,
            workingDirectory: File?,
            totalDuration: Double?,
            totalFrames: Long?,
        ): Pair<Int, String> = 0 to output
    }
}
