package ui.progress

import data.Message
import data.timeCalculator.DefaultTimeCalculator
import java.util.*
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ProgressTest {
    private val messages: ResourceBundle = Message().messages
    private val progress: ProgressDefault = ProgressDefault(DefaultTimeCalculator(), messages)

    @Test
    fun progressHandleProgressUpdateParsesFfmpegLinesWithoutBlocking() {
        assertDoesNotThrow {
            progress.handleProgressUpdate("time=01:00:00 speed=25.5x", 10_000.0)
            progress.handleProgressUpdate("frame=  120", 0.0, 240)
            progress.close()
        }

        assertTrue(!progress.wasCancelled)
    }
}
