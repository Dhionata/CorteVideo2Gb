package ui.userNotifier

import data.Message
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import ui.OperationCancelledException

class JOptionPaneUserNotifierCancellationTest {
    private val notifier = JOptionPaneUserNotifier(Message().messages)

    @Test
    fun requireOptionIndexThrowsCancellationForClosedDialogs() {
        assertThrows(OperationCancelledException::class.java) {
            notifier.requireOptionIndex(-1, 2, "cancelled")
        }
    }

    @Test
    fun requireSelectionReturnsSelectedValue() {
        assertEquals("libx264", notifier.requireSelection("libx264", "cancelled"))
    }
}
