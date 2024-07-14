package ui

import org.junit.jupiter.api.Assertions
import org.junit.jupiter.api.Test

class JOptionPaneUserNotifierTest {
    private val jOptionPaneUserNotifier = JOptionPaneUserNotifier()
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
}
