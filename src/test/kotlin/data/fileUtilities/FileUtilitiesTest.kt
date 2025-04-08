package data.fileUtilities

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files

class FileUtilitiesTest {

    private val fileUtilities: FileUtilities = FileUtilitiesDefault()

    /* interface FileUtilities {


        fun areItEmpty(file: File): Boolean
    } */

    @Test
    fun areItEmpty() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "file.txt")

        Assertions.assertDoesNotThrow {
            if (!file.exists()) {
                file.createNewFile()
            }
            Assertions.assertFalse(fileUtilities.areItEmpty(file))
        }

        tempDir.deleteRecursively()
    }

    @Test
    fun openOnExit() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "file.txt")

        Assertions.assertDoesNotThrow {
            if (!file.exists()) {
                file.createNewFile()
            }
            fileUtilities.openOnExit(file)
        }

        Assertions.assertTrue(file.exists())
        tempDir.deleteRecursively()
    }

    @Test
    fun clearDirectory() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file1 = File(tempDir, "file1.txt")

        Assertions.assertDoesNotThrow {
            if (!file1.exists()) {
                file1.createNewFile()
            }

            fileUtilities.clearDirectory(tempDir)
        }

        Assertions.assertTrue(tempDir.listFiles()?.isEmpty() == true)
        tempDir.deleteRecursively()
    }

    @Test
    fun generateUniqueFileName_FileDoesNotExist() {
        val tempDir = Files.createTempDirectory("testDir").toFile()
        val file = File(tempDir, "non_existing_file.txt")

        Assertions.assertDoesNotThrow {
            val uniqueFile = fileUtilities.generateUniqueFileName(file)
            Assertions.assertEquals(file.path, uniqueFile.path)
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
            Assertions.assertNotEquals(file.path, uniqueFile.path)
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
