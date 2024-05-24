package ui

interface UserNotifier {
    fun showError(message: String)
    fun showWarning(message: String)
    fun showInfo(message: String)
    fun again(): Boolean
}
