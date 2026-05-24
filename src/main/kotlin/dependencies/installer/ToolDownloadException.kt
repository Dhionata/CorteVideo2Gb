package dependencies.installer

/**
 * Exception thrown when downloading or verifying a tool fails.
 *
 * @property reason The specific reason for the failure.
 * @param message The detailed error message.
 * @param cause The underlying exception, if any.
 */
class ToolDownloadException(
    val reason: ToolDownloadFailureReason,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
