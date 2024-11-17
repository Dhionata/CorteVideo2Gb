package data

import data.fileUtilities.FileUtilities
import data.fileUtilities.FileUtilitiesDefault
import org.junit.jupiter.api.Assertions
import java.io.File
import java.nio.file.Files
import kotlin.test.Test

class FileUtilitiesTest {

    private val fileUtilities: FileUtilities = FileUtilitiesDefault()

    @Test
    fun generateUniqueFileName_FileDoesNotExist() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "non_existing_file.txt")

        Assertions.assertDoesNotThrow {
            val uniqueFile = fileUtilities.generateUniqueFileName(file)
            Assertions.assertEquals(file.absolutePath, uniqueFile.absolutePath)
        }

        tempDir.deleteRecursively()
    }

    @Test
    fun generateUniqueFileName_FileExists() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "existing_file.txt")
        file.createNewFile()

        Assertions.assertDoesNotThrow {
            val uniqueFile = fileUtilities.generateUniqueFileName(file)
            Assertions.assertNotEquals(file.absolutePath, uniqueFile.absolutePath)
            Assertions.assertFalse(uniqueFile.exists())
        }

        tempDir.deleteRecursively()
    }

    @Test
    fun generateUniqueFileName_FileWithCounter() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "file_1.txt")
        file.createNewFile()

        Assertions.assertDoesNotThrow {
            val uniqueFile = fileUtilities.generateUniqueFileName(file)
            Assertions.assertEquals("file_2.txt", uniqueFile.name)
            Assertions.assertFalse(uniqueFile.exists())
        }

        tempDir.deleteRecursively()
    }

    @Test
    fun generateUniqueFileName_FileWithComplexName() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "my.document.version_3.2.txt")
        file.createNewFile()

        Assertions.assertDoesNotThrow {
            val uniqueFile = fileUtilities.generateUniqueFileName(file)
            Assertions.assertEquals("my.document.version_3.2_1.txt", uniqueFile.name)
            Assertions.assertFalse(uniqueFile.exists())
        }

        tempDir.deleteRecursively()
    }
}
