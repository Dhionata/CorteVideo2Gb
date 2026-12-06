package data.command

import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

/**
 * Resolves the external tools used by the application to an absolute path once per process.
 *
 * ProcessBuilder does not invoke a shell, but resolving known tools up front prevents a later
 * PATH mutation from silently selecting a different executable during the same run. If a tool is
 * not found, the original name is retained so the existing dependency/error flow is preserved.
 */
object ExecutableResolver {
    private val knownExecutables = setOf("ffmpeg", "ffprobe", "mediainfo", "mkvmerge", "winget", "yt-dlp")
    private val resolvedExecutables = ConcurrentHashMap<String, String>()

    fun resolve(command: Array<String>): Array<String> {
        if (command.isEmpty()) return command

        val executable = command[0]
        if (isPath(executable)) return command

        val normalizedName = executable.substringAfterLast('/').substringAfterLast('\\')
            .removeSuffix(".exe")
            .lowercase()
        if (normalizedName !in knownExecutables) return command

        val resolved = resolvedExecutables.computeIfAbsent(executable) {
            findOnPath(executable) ?: executable
        }
        return arrayOf(resolved, *command.copyOfRange(1, command.size))
    }

    fun resolve(command: List<String>): List<String> = resolve(command.toTypedArray()).toList()

    private fun isPath(executable: String): Boolean {
        return File(executable).isAbsolute || executable.contains('/') || executable.contains('\\')
    }

    private fun findOnPath(executable: String): String? {
        val path = System.getenv("PATH") ?: return null
        val isWindows = System.getProperty("os.name").contains("win", ignoreCase = true)
        val names = if (isWindows && !executable.endsWith(".exe", ignoreCase = true)) {
            listOf(executable, "$executable.exe")
        } else {
            listOf(executable)
        }

        for (directory in path.split(File.pathSeparator)) {
            if (directory.isBlank()) continue
            for (name in names) {
                val candidate = File(directory, name)
                if (Files.isRegularFile(candidate.toPath())) {
                    return runCatching { candidate.toPath().toRealPath().toString() }
                        .getOrElse { candidate.absolutePath }
                }
            }
        }
        return null
    }
}
