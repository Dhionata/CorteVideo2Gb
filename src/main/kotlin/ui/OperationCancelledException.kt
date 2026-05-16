package ui

/**
 * Exception thrown when a user cancels an operation (e.g., closing a dialog, hitting a cancel button).
 *
 * This allows the application to gracefully abort the current task flow and return to a stable state,
 * typically the main menu, without crashing or showing an error dialog.
 */
class OperationCancelledException(message: String = "Operation cancelled by user.") :
    RuntimeException(message)
