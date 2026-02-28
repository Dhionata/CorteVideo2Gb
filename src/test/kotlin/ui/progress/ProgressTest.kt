package ui.progress

import data.Message
import data.timeCalculator.DefaultTimeCalculator
import data.timeCalculator.TimeCalculator
import java.util.*
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class ProgressTest {

    private val messages: ResourceBundle = Message().messages
    private val timeCalculator: TimeCalculator = DefaultTimeCalculator()
    private val progress: Progress = ProgressDefault(timeCalculator, messages)

    @Test
    fun progressFrame() {
        Assertions.assertDoesNotThrow {
            for (i in 0..1000) {
                Thread.sleep(100)
                progress.updateProgress(i / 10.0, (1000.0 - i) / 10.0)
            }
        }
    }

    @Test
    fun progressHandleProgressUpdate() {
        Assertions.assertDoesNotThrow {
            progress.handleProgressUpdate("time=01:00:00  speed=25.5x", 10000.0)
            Thread.sleep(100000)
        }
    }

    @Test
    fun progressHandleProgressUpdateWithSpaces() {
        Assertions.assertDoesNotThrow {
            progress.handleProgressUpdate("time=  01:00:00  speed=  25.5x", 10000.0)
        }
    }
}
