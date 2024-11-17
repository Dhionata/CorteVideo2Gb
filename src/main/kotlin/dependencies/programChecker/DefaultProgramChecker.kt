package dependencies.programChecker

import java.util.logging.Logger

class DefaultProgramChecker : ProgramChecker {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun isProgramInstalled(programName: String, version: String): Boolean {
        return try {
            val command = arrayOf<String>(programName, version)
            logger.info(command.joinToString(" "))
            val process = ProcessBuilder(*command).redirectErrorStream(true).start()
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (e: Exception) {
            logger.warning("falha na verificação da instalação!\n${e.message}")
            false
        }
    }
}
