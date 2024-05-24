import ui.JOptionPaneUserNotifier

fun main() {
    try {
        MainApp().run()
    } catch (e: Exception) {
        JOptionPaneUserNotifier().showError("Programa teve o seguinte desfecho\n${e.message}")
    }
}
