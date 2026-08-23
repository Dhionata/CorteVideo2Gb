package data.fileUtilities

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class DefaultDirectoryVideoScannerTest {

    private val scanner = DefaultDirectoryVideoScanner()

    @Test
    fun `test recursive scanning discovers all video files across multiple nested subdirectories`() {
        val rootDir = Files.createTempDirectory("nestedVideoScanTest").toFile()
        try {
            // Main directory x with subfolders a, b, c, d, e, f
            val dirX = File(rootDir, "x").apply { mkdirs() }
            val dirA = File(dirX, "a").apply { mkdirs() }
            val dirB = File(dirX, "b").apply { mkdirs() }
            val dirC = File(dirX, "c").apply { mkdirs() }
            val dirD = File(dirX, "d").apply { mkdirs() }
            val dirE = File(dirX, "e").apply { mkdirs() }
            val dirF = File(dirX, "f").apply { mkdirs() }

            // Nested deep subdirectories inside a and b
            val dirAChild = File(dirA, "deep_season_1").apply { mkdirs() }
            val dirBChild = File(dirB, "extra").apply { mkdirs() }
            val dirBDeepChild = File(dirBChild, "nested").apply { mkdirs() }

            // Create valid video files
            File(dirA, "clip1.mp4").apply { writeText("video content 1") }
            File(dirAChild, "clip2.mkv").apply { writeText("video content 2") }
            File(dirBDeepChild, "movie.webm").apply { writeText("video content 3") }
            File(dirC, "sample.mov").apply { writeText("video content 4") }
            File(dirD, "animation.ts").apply { writeText("video content 5") }
            File(dirE, "film.avi").apply { writeText("video content 6") }

            // Non-video or empty files
            File(dirF, "empty.mp4").createNewFile() // empty 0-byte file
            File(dirA, "subtitles.srt").writeText("1\n00:00 -> 00:01\nHi")
            File(dirC, "notes.txt").writeText("some notes")
            File(dirD, "cover.png").writeText("fake image bytes")

            // Test selecting individual subfolders a, b, c, d, e, f
            val selectedFolders = listOf(dirA, dirB, dirC, dirD, dirE, dirF)
            val discoveredVideos = scanner.scanForVideoFiles(selectedFolders)

            assertEquals(6, discoveredVideos.size)
            val foundNames = discoveredVideos.map { it.name }.toSet()
            assertTrue(foundNames.contains("clip1.mp4"))
            assertTrue(foundNames.contains("clip2.mkv"))
            assertTrue(foundNames.contains("movie.webm"))
            assertTrue(foundNames.contains("sample.mov"))
            assertTrue(foundNames.contains("animation.ts"))
            assertTrue(foundNames.contains("film.avi"))

            // Test selecting parent directory x directly
            val discoveredFromX = scanner.scanForVideoFiles(listOf(dirX))
            assertEquals(6, discoveredFromX.size)
        } finally {
            rootDir.deleteRecursively()
        }
    }

    @Test
    fun `test scan handles empty directory, individual files and deduplicates overlapping sources`() {
        val rootDir = Files.createTempDirectory("dedupScanTest").toFile()
        try {
            val emptyDir = File(rootDir, "emptyDir").apply { mkdirs() }
            val dirWithVideo = File(rootDir, "folder").apply { mkdirs() }
            val video = File(dirWithVideo, "sample.mp4").apply { writeText("mp4 data") }

            // Overlapping sources: both parent dir and the specific video file
            val result = scanner.scanForVideoFiles(listOf(emptyDir, dirWithVideo, video))

            assertEquals(1, result.size)
            assertEquals("sample.mp4", result.first().name)
        } finally {
            rootDir.deleteRecursively()
        }
    }
}
