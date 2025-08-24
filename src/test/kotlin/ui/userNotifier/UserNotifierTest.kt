package ui.userNotifier

import data.Message
import data.streams.audio.SimplifiedAudioStream
import java.util.*
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class UserNotifierTest {
    private val messages: ResourceBundle = Message().messages
    private val userNotifier: UserNotifier = JOptionPaneUserNotifier(messages)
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
    fun adjustAudioStreams() {
        Assertions.assertDoesNotThrow {
            userNotifier.adjustAudioStreams(listOf(SimplifiedAudioStream("test", "test", "test", "test", "test", "0, 0, 0, 0, 0, 0")))
        }
    }
}
