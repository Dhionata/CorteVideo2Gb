package ui

import data.streams.audio.SimplifiedAudioStream
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.progress.Progress
import ui.progress.ProgressFrame

class UserNotifierTest {
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier()
    private val message = "test"

    @Test
    fun showError() {
        Assertions.assertDoesNotThrow { userNotifier.showError(message) }
    }

    @Test
    fun showWarning() {
        Assertions.assertDoesNotThrow { userNotifier.showWarning(message) }
    }

    @Test
    fun showInfo() {
        Assertions.assertDoesNotThrow { userNotifier.showInfo(message) }
    }

    @Test
    fun again() {
        Assertions.assertDoesNotThrow { userNotifier.again() }
    }

    @Test
    fun smallFile() {
        Assertions.assertDoesNotThrow { userNotifier.smallFile() }
    }

    @Test
    fun noFreeSpace() {
        Assertions.assertDoesNotThrow { userNotifier.noFreeSpace() }
    }

    @Test
    fun option() {
        Assertions.assertDoesNotThrow { userNotifier.option() }
    }

    @Test
    fun progressFrame() {
        Assertions.assertDoesNotThrow {
            val progressFrame: Progress = ProgressFrame()
            for (i in 0..1000) {
                Thread.sleep(100)
                progressFrame.updateProgress(i / 10.0, (1000.0 - i) / 10.0)
            }
        }
    }

    @Test
    fun adjustAudioStreams() {
        Assertions.assertDoesNotThrow {
            userNotifier.adjustAudioStreams(listOf(SimplifiedAudioStream("test", "test", "test", "test", "test", "0, 0, 0, 0, 0, 0")))
        }
    }
}
