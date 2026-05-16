package dependencies.installer

/**
 * Data class representing the expected properties of an external tool release to be downloaded.
 *
 * @property version The version string of the tool.
 * @property downloadUrl The URL from where the tool archive can be downloaded.
 * @property sha256 The expected SHA-256 checksum of the extracted executable for integrity verification.
 * @property executableName The name of the executable file inside the archive.
 */
data class ToolReleaseManifest(
    val version: String,
    val downloadUrl: String,
    val sha256: String,
    val executableName: String,
)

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
