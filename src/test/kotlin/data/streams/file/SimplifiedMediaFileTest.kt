package data.streams.file

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.io.File

class SimplifiedMediaFileTest {
    private val file = File("src/test/resources/test.mkv")

    @Test
    fun createFromProvidersMergesPreferredFields() {
        val providers =
            listOf(
                SimplifiedMediaFile(
                    originalFile = file,
                    formatName = "Matroska",
                    bitrate = "1000"
                ),
                SimplifiedMediaFile(
                    originalFile = file,
                    duration = "00:00:10.000"
                )
            )

        val simplifiedMediaFile = SimplifiedMediaFile.createFromProviders(providers, file)

        assertEquals("Matroska", simplifiedMediaFile.formatName)
        assertEquals("00:00:10.000", simplifiedMediaFile.duration)
        assertEquals("1000", simplifiedMediaFile.bitrate)
        assertNotNull(simplifiedMediaFile.originalFile)
    }
}
