package ui.userNotifier

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import support.FakeUserNotifier

class UserNotifierTest {
    private val userNotifier = FakeUserNotifier()

    @Test
    fun fakeNotifierStoresMessagesAndSelections() {
        userNotifier.showError("error")
        userNotifier.showWarning("warning")
        userNotifier.showInfo("info")

        assertEquals(listOf("error"), userNotifier.errorMessages)
        assertEquals(listOf("warning"), userNotifier.warningMessages)
        assertEquals(listOf("info"), userNotifier.infoMessages)
    }
}
