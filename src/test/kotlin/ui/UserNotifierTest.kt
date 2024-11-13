package ui

import data.Message
import interfaces.Progress
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.interfaces.ProgressFrame
import ui.interfaces.UserNotifier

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
            for (i in 0..100) {
                Thread.sleep(1000)
                progressFrame.updateProgress(i, Message().messages.getString("tempo_restante") + " $i")
                println(i)
            }
        }
    }

    @Test
    fun adjustAudioStreams() {
        Assertions.assertDoesNotThrow {
            userNotifier.adjustAudioStreams(listOf(mapOf(Pair("Test1", "Test2")), mapOf(Pair("Test3", "Test4"))))
        }
    }
}
