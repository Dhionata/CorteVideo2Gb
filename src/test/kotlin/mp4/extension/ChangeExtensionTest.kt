package mp4.extension

import java.io.File
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow

class ChangeExtensionTest {

    private val changeExtension: ChangeExtension = ChangeExtensionDefault()
    private val fileMKV: File = File("src/test/resources/test.mkv")

    @Test
    fun testChangeExtension() {
        assertDoesNotThrow {
            changeExtension.changeExtension(fileMKV)
        }
    }
}
