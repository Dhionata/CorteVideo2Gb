package ui

class OperationCancelledException(message: String = "Operation cancelled by user.") :
    RuntimeException(message)
