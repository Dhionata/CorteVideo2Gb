package ui

import data.Message
import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test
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
    fun divideOrMerge() {
        Assertions.assertDoesNotThrow { jOptionPaneUserNotifier.divideOrMerge() }
    }

    @Test
    fun progressFrame() {
        Assertions.assertDoesNotThrow {
            val progressFrame = JOptionPaneUserNotifier().ProgressFrame(null)
            progressFrame.frame.isVisible = true
            for (i in 0..100) {
                Thread.sleep(1000)
                progressFrame.updateProgress(i)
                progressFrame.updateStatusLabel(Message().messages.getString("tempo_restante") + " $i")
                if (!progressFrame.frame.isVisible) break
            }
        }
    }
}
