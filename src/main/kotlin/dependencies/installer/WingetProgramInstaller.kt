package dependencies.installer

import java.util.logging.Logger

class WingetProgramInstaller : ProgramInstaller {
    private val logger = Logger.getLogger(this.javaClass.name)

    override fun installProgram(installCommand: List<String>): Boolean {
        return try {
            val process = ProcessBuilder(installCommand).redirectErrorStream(true).start()
            val reader = process.inputStream.bufferedReader()
            reader.lines().forEach { logger.info(it) }
            val exitCode = process.waitFor()
            exitCode == 0
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}
