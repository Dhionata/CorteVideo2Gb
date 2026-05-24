package dependencies.installer

/**
 * Enumeration of reasons why a tool download or verification might fail.
 */
enum class ToolDownloadFailureReason {
    NETWORK,
    INTEGRITY,
    PERMISSION,
    INVALID_SOURCE,
    MISSING_EXECUTABLE,
}
