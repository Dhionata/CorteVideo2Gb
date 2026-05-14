package data.streams.file

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test

class SimplifiedMediaFileTest {
    private val file = File("src/test/resources/test.mkv")

    @Test
    fun createFromProvidersMergesPreferredFields() {
        val providers =
            listOf(
                SimplifiedMediaFile(
                    originalFile = file,
                    formatName = "Matroska",
                    duration = null,
                    bitrate = "1000"
                ),
                SimplifiedMediaFile(
                    originalFile = file,
                    formatName = null,
                    duration = "00:00:10.000",
                    bitrate = null
                )
            )

        val simplifiedMediaFile = SimplifiedMediaFile.createFromProviders(providers, file)

        assertEquals("Matroska", simplifiedMediaFile.formatName)
        assertEquals("00:00:10.000", simplifiedMediaFile.duration)
        assertEquals("1000", simplifiedMediaFile.bitrate)
        assertNotNull(simplifiedMediaFile.originalFile)
    }
}
