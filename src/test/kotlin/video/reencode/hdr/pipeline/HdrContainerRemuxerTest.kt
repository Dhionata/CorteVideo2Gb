package video.reencode.hdr.pipeline

import data.command.CommandRunner
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import video.reencode.hdr.validation.HdrContainer
import video.reencode.hdr.validation.HdrInputInfo
import java.io.File
import java.nio.file.Files

class HdrContainerRemuxerTest {
    @Test
    fun `preserves MKV compatible tracks and maps transformed video explicitly`() {
        val source = Files.createTempFile("source", ".mkv").toFile()
        val transformed = Files.createTempFile("video", ".hevc").toFile()
        val destination = Files.createTempFile("output", ".mkv").toFile().apply { delete() }
        val runner = CreatingCommandRunner()

        try {
            HdrContainerRemuxer(runner).remux(
                source,
                transformed,
                HdrInputInfo(HdrContainer.MATROSKA, 0, "hevc", "24000/1001", null, null),
                destination,
            )
            val command = runner.commands.single()
            assertTrue(command.containsAll(listOf("-map", "0:v:0", "1:a?", "1:s?", "1:d?", "1:t?")))
            assertTrue(command.containsAll(listOf("-map_metadata", "1", "-map_chapters", "1")))
        } finally {
            source.delete()
            transformed.delete()
            destination.delete()
        }
    }

    @Test
    fun `uses MP4 video tag and faststart`() {
        val source = Files.createTempFile("source", ".mp4").toFile()
        val transformed = Files.createTempFile("video", ".hevc").toFile()
        val destination = Files.createTempFile("output", ".mp4").toFile().apply { delete() }
        val runner = CreatingCommandRunner()

        try {
            HdrContainerRemuxer(runner).remux(
                source,
                transformed,
                HdrInputInfo(HdrContainer.MP4, 0, "hevc", "25/1", null, null),
                destination,
            )
            val command = runner.commands.single()
            assertTrue(command.containsAll(listOf("-tag:v", "hvc1", "-movflags", "+faststart")))
            assertTrue("1:t?" !in command)
        } finally {
            source.delete()
            transformed.delete()
            destination.delete()
        }
    }

    private class CreatingCommandRunner : CommandRunner {
        val commands = mutableListOf<List<String>>()

        override fun runCommand(
            command: Array<String>,
            workingDirectory: File?,
            totalDuration: Double?,
            totalFrames: Long?,
        ): Pair<Int, String> {
            commands += command.toList()
            File(command.last()).writeBytes(byteArrayOf(1))
            return 0 to ""
        }
    }
}
