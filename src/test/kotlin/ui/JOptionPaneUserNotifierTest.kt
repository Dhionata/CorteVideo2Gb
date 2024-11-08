package ui

import data.Message
import interfaces.Progress
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
import ui.interfaces.ProgressFrame
import ui.interfaces.UserNotifier

class JOptionPaneUserNotifierTest {
    private val jOptionPaneUserNotifier: UserNotifier = JOptionPaneUserNotifier()
    private val message = "test"

    @Test
    fun showError() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.showError(message) }
    }

    @Test
    fun showWarning() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.showWarning(message) }
    }

    @Test
    fun showInfo() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.showInfo(message) }
    }

    @Test
    fun again() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.again() }
    }

    @Test
    fun smallFile() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.smallFile() }
    }

    @Test
    fun noFreeSpace() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.noFreeSpace() }
    }

    @Test
    fun option() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.option() }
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
            jOptionPaneUserNotifier.adjustAudioStreams(listOf(mapOf(Pair("Test1", "Test2")), mapOf(Pair("Test3", "Test4"))))
        }
    }
}
