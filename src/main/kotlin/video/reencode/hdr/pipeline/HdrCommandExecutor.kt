package video.reencode.hdr.pipeline

import data.command.CommandRunner
import java.io.File

/** Executes one external HDR pipeline command and converts non-zero results into useful errors. */
class HdrCommandExecutor(
    private val commandRunner: CommandRunner,
) {
    fun run(command: List<String>, workingDirectory: File? = null): String {
        val (exitCode, output) = commandRunner.runCommand(command.toTypedArray(), workingDirectory)
        if (exitCode != 0) {
            throw IllegalStateException(
                "Comando HDR falhou com código $exitCode: ${command.firstOrNull() ?: "desconhecido"}. " +
                        output.takeLast(4_000)
            )
        }
        return output
    }
}
