package mp4.extension

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import java.io.File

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
