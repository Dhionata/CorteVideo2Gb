package dependencies.installer

data class ToolReleaseManifest(
    val version: String,
    val downloadUrl: String,
    val sha256: String,
    val executableName: String,
)

enum class ToolDownloadFailureReason {
    NETWORK,
    INTEGRITY,
    PERMISSION,
    INVALID_SOURCE,
    MISSING_EXECUTABLE,
}

class ToolDownloadException(
    val reason: ToolDownloadFailureReason,
    message: String,
    cause: Throwable? = null,
) : RuntimeException(message, cause)
