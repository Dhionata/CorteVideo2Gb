package dependencies.manager

/**
 * Data class representing a system dependency required by the application.
 *
 * @property name The display name of the dependency (e.g., "FFmpeg").
 * @property command The primary command or executable name used to check its presence.
 * @property version The argument to pass to the command to check its version.
 * @property installArgs The list of arguments to pass to the installer (e.g., winget arguments).
 */
data class Dependency(
    val name: String,
    val command: String,
    val version: String,
    val installArgs: List<String>,
)
